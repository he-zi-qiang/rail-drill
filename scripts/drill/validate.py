#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""演练剧本校验脚本（M1 AI 情景演练，负责人：何梓强）

校验 scripts/drill/ 下的剧本 JSON 是否符合《项目规划文档》V2.2 第六章（6.3）与
第九章（drill_script、drill_node）的口径，并核对 clause_code 是否真实存在于
docs/车站应急处置预案（教学模拟）.md。

用法（在仓库根目录 rail-drill/ 下执行）：
    python3 scripts/drill/validate.py                  # 校验本目录全部 *.json
    python3 scripts/drill/validate.py scripts/drill/1-站台门夹人夹物.json
    python3 scripts/drill/validate.py --bindings       # 另外打印“条款—剧本绑定”表
    python3 scripts/drill/validate.py --write-bindings # 把绑定表写回预案附录 A

只依赖 Python 3 标准库。退出码：0 通过（可有警告）；1 有错误；2 文件或参数错误。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import unicodedata
from decimal import ROUND_HALF_UP, Decimal
from fractions import Fraction
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
DEFAULT_PLAN = REPO / "docs" / "车站应急处置预案（教学模拟）.md"

# ---------------------------------------------------------------- 口径常量
ACTION_DIMENSIONS = {"SAFETY", "REPORT", "TIMELINESS"}  # 6.3.1：dimension 取三者之一
RATIO_DIMENSIONS = ("SAFETY", "REPORT")  # 6.3.4：S_d = clamp(25×H_d÷W_d − P_d, 0, 25)
VIOLATION_DIMENSIONS = set(RATIO_DIMENSIONS)  # P_d 只出现在 SAFETY/REPORT 公式中
AI_ROLES = {"PASSENGER", "DISPATCHER"}  # 表 9-5
SCRIPT_STATUS = {"DRAFT", "PUBLISHED", "ARCHIVED"}  # 表 9-11
POST_IDS = {1, 2, 3}  # _约定：1 站务员、2 行车值班员、3 值班站长
RULE_FULL = 25  # 每个规则维度满分
RUBRIC_TOTAL = 25  # COMMUNICATION 满分，由评分官依 rubric 给出
LINE_MAX = 60  # 台词 ≤ 60 字（6.3.2 第 5 步）
LATE_RATE = Fraction(3, 10)  # 每晚一轮扣减 30%
OPTION_LEN_RATIO = (0.6, 1.5)  # “长度相近”的容差：干扰项长度 ÷ 规范项长度
NEGATIONS = ("没有", "不要", "不用", "无需", "不", "没", "未", "别", "勿")  # 简化否定词表

# _约定.md“演示数据固定编号”：剧本 1、2
FIXED_SCRIPTS = {
    1: {"title": "站台门夹人夹物", "scene_type": "PSD_ENTRAPMENT"},
    2: {"title": "车站火灾初期处置", "scene_type": "STATION_FIRE"},
}
FIXED_COMMON = {"post_id": 1, "status": "PUBLISHED", "version": 1, "pass_score": 80, "max_total_turns": 16}
KNOWN_SCENES = {v["scene_type"] for v in FIXED_SCRIPTS.values()}

TOP_FIELDS = [
    ("title", "str"), ("scene_type", "str"), ("post_id", "int"), ("fact_card", "str"),
    ("rubric", "list"), ("pass_score", "int"), ("max_total_turns", "int"),
    ("version", "int"), ("status", "str"), ("nodes", "list"),
]
TOP_OPTIONAL = [("script_code", "str")]  # drill_script.script_code（补充）
NODE_FIELDS = [
    ("seq", "int"), ("title", "str"), ("ai_role", "str"), ("opening_line", "str"),
    ("max_turns", "int"), ("key_actions", "list"), ("violations", "list"),
    ("fallback_options", "list"),
]
NODE_OPTIONAL = [("preset_lines", "list")]  # drill_node.preset_lines（补充）
ACTION_FIELDS = [
    ("code", "str"), ("name", "str"), ("required", "bool"), ("dimension", "str"),
    ("weight", "number"), ("expect_turn", "int"), ("keywords", "list"), ("clause_code", "str"),
]
VIOLATION_FIELDS = [
    ("code", "str"), ("name", "str"), ("penalty", "number"), ("dimension", "str"),
    ("clause_code", "str"),
]
OPTION_FIELDS = [("id", "str"), ("text", "str"), ("action_codes", "list"), ("violation_codes", "list")]
RUBRIC_FIELDS = [("item", "str"), ("score", "number"), ("desc", "str")]

CN_NUM = {"一": 1, "二": 2, "三": 3, "四": 4, "五": 5, "六": 6, "七": 7, "八": 8, "九": 9}


# ---------------------------------------------------------------- 工具
class Report:
    def __init__(self) -> None:
        self.errors: list[str] = []
        self.warnings: list[str] = []
        self.infos: list[str] = []

    def error(self, where: str, msg: str) -> None:
        self.errors.append(f"[错误] {where}：{msg}")

    def warn(self, where: str, msg: str) -> None:
        self.warnings.append(f"[警告] {where}：{msg}")

    def info(self, msg: str) -> None:
        self.infos.append(f"  {msg}")

    def extend(self, other: "Report") -> None:
        self.errors += other.errors
        self.warnings += other.warnings
        self.infos += other.infos


def type_ok(value, kind: str) -> bool:
    if kind == "str":
        return isinstance(value, str) and value.strip() != ""
    if kind == "int":
        return type(value) is int
    if kind == "bool":
        return type(value) is bool
    if kind == "number":
        return type(value) in (int, float)
    if kind == "list":
        return isinstance(value, list)
    return False


TYPE_NAME = {"str": "非空字符串", "int": "整数", "bool": "布尔值", "number": "数值", "list": "数组"}


def check_fields(obj, fields, optional, where: str, rep: Report) -> bool:
    """检查必填字段齐全且类型正确；多余字段给警告。返回是否全部合格。"""
    if not isinstance(obj, dict):
        rep.error(where, "应为 JSON 对象")
        return False
    ok = True
    for name, kind in fields:
        if name not in obj:
            rep.error(where, f"缺少字段 {name}")
            ok = False
        elif not type_ok(obj[name], kind):
            rep.error(where, f"字段 {name} 应为{TYPE_NAME[kind]}，实际为 {obj[name]!r}")
            ok = False
    for name, kind in optional:
        if name in obj and not type_ok(obj[name], kind):
            rep.error(where, f"字段 {name} 应为{TYPE_NAME[kind]}")
            ok = False
    known = {n for n, _ in fields} | {n for n, _ in optional}
    for name in obj:
        if name not in known:
            rep.warn(where, f"未定义的字段 {name}（规划文档无此字段，导入时会被忽略）")
    return ok


def normalize(text: str) -> str:
    """全半角统一并去掉空白（与 6.3.2 的归一化思路一致，标点保留以免跨句误判否定）。"""
    return re.sub(r"\s+", "", unicodedata.normalize("NFKC", text))


def keyword_hit(text: str, keyword: str) -> bool:
    """keyword 在 text 中出现，且至少有一处前面不紧挨否定词。"""
    text, keyword = normalize(text), normalize(keyword)
    start = 0
    while True:
        i = text.find(keyword, start)
        if i < 0:
            return False
        prefix = text[max(0, i - 2):i]
        if not any(prefix.endswith(n) for n in NEGATIONS):
            return True
        start = i + 1


def action_matched(text: str, keywords) -> bool:
    """keywords 组间“且”、组内“或”（6.3.1）。"""
    return all(any(keyword_hit(text, k) for k in group) for group in keywords)


def fmt(x) -> str:
    d = Decimal(x.numerator) / Decimal(x.denominator) if isinstance(x, Fraction) else Decimal(str(x))
    d = d.quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)
    return format(d.normalize(), "f")


def clamp(x, lo, hi):
    return max(lo, min(hi, x))


def load_json(path: Path, rep: Report):
    def no_dup(pairs):
        seen = {}
        for k, v in pairs:
            if k in seen:
                rep.error(path.name, f"JSON 键重复：{k}")
            seen[k] = v
        return seen

    try:
        return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=no_dup)
    except json.JSONDecodeError as e:
        rep.error(path.name, f"JSON 语法错误：第 {e.lineno} 行第 {e.colno} 列 {e.msg}")
        return None


# ---------------------------------------------------------------- 预案解析
def cn_to_int(s: str) -> int:
    if s == "十":
        return 10
    if s.startswith("十"):
        return 10 + CN_NUM[s[1]]
    if "十" in s:
        a, _, b = s.partition("十")
        return CN_NUM[a] * 10 + (CN_NUM[b] if b else 0)
    return CN_NUM[s]


def parse_plan(path: Path, rep: Report):
    """返回 (doc_code, clauses)，clauses 为 {clause_code: (章号, 条标题, 正文)}，按文中顺序。"""
    where = path.name
    text = path.read_text(encoding="utf-8")
    m = re.search(r"文档编码\s*[|｜:：]\s*([A-Za-z]+\d+)", text)
    if not m:
        rep.error(where, "未找到“文档编码”")
        return None, {}
    doc_code = m.group(1)
    if "教学模拟" not in text or "非真实运营文件" not in text:
        rep.error(where, "缺少“教学模拟，非真实运营文件”标注")
    if "AI 辅助编写" not in text and "AI辅助编写" not in text:
        rep.error(where, "缺少“由 AI 辅助编写”标注")

    clauses: dict[str, tuple[int, str, str]] = {}
    chapter = 0
    expect_y = 1
    for lineno, line in enumerate(text.splitlines(), 1):
        hm = re.match(r"^##\s*第([一二三四五六七八九十]+)章\s*(\S.*)$", line)
        if hm:
            n = cn_to_int(hm.group(1))
            if n != chapter + 1:
                rep.error(where, f"第 {lineno} 行：章序号不连续（上一章为第 {chapter} 章，此处为第 {n} 章）")
            chapter, expect_y = n, 1
            continue
        cm = re.match(r"^\*\*(\d+)\.(\d+)\s+([^*]+?)\*\*\s*(.*)$", line)
        if cm:
            x, y, title, body = int(cm.group(1)), int(cm.group(2)), cm.group(3).strip(), cm.group(4).strip()
            code = f"{doc_code}-{x}.{y}"
            if x != chapter:
                rep.error(where, f"第 {lineno} 行：条号 {x}.{y} 不在第 {x} 章内（当前为第 {chapter} 章）")
            if y != expect_y:
                rep.error(where, f"第 {lineno} 行：条号 {x}.{y} 不连续（应为 {chapter}.{expect_y}）")
            if code in clauses:
                rep.error(where, f"第 {lineno} 行：条款编码 {code} 重复")
            if not body:
                rep.error(where, f"第 {lineno} 行：条款 {code} 无正文")
            clauses[code] = (x, title, body)
            expect_y = y + 1
    if not clauses:
        rep.error(where, "未解析到任何条款（格式应为 **X.Y 标题** 正文）")
    return doc_code, clauses


# ---------------------------------------------------------------- 评分（规则 75 分参考实现）
def required_actions(script):
    return [(n["seq"], a) for n in script["nodes"] for a in n["key_actions"] if a.get("required")]


def rule_scores(script, hits: dict, triggered=()):
    """按 6.3.4 计算三项规则分。hits：动作编码 → 节点内命中轮次（未命中为 None）。

    返回 (分维得分 dict, 扣分条目 list)。扣分条目格式与 10.5 节 deductions 对应。
    """
    req = required_actions(script)
    violations = {v["code"]: v for n in script["nodes"] for v in n["violations"]}
    scores, deductions = {}, []
    for d in RATIO_DIMENSIONS:
        acts = [a for _, a in req if a["dimension"] == d]
        w_d = sum(Fraction(a["weight"]) for a in acts)
        h_d = sum(Fraction(a["weight"]) for a in acts if hits.get(a["code"]) is not None)
        p_d = sum(Fraction(violations[c]["penalty"]) for c in triggered if violations[c]["dimension"] == d)
        scores[d] = clamp(RULE_FULL * h_d / w_d - p_d, 0, RULE_FULL) if w_d else Fraction(0)
        for a in acts:
            if hits.get(a["code"]) is None:
                deductions.append((d, RULE_FULL * Fraction(a["weight"]) / w_d, a["code"], "未完成", a["clause_code"]))
        for c in triggered:
            v = violations[c]
            if v["dimension"] == d:
                deductions.append((d, Fraction(v["penalty"]), c, "违规", v["clause_code"]))
    w_all = sum(Fraction(a["weight"]) for _, a in req)
    t_total = Fraction(0)
    for _, a in req:
        hit = hits.get(a["code"])
        if hit is None:
            rate, why = Fraction(1), "未完成"
        else:
            late = max(0, hit - a["expect_turn"])
            rate, why = min(Fraction(1), LATE_RATE * late), f"晚 {late} 轮"
        if rate:
            pts = Fraction(a["weight"]) / w_all * RULE_FULL * rate
            t_total += pts
            deductions.append(("TIMELINESS", pts, a["code"], why, a["clause_code"]))
    scores["TIMELINESS"] = clamp(RULE_FULL - t_total, 0, RULE_FULL)
    scores["RULE"] = scores["SAFETY"] + scores["REPORT"] + scores["TIMELINESS"]
    return scores, deductions


def final_score(rule, ai_score, extra) -> Fraction:
    return clamp(Fraction(rule) + Fraction(ai_score) - Fraction(extra), 0, 100)


# ---------------------------------------------------------------- 剧本校验
def validate_script(path: Path, doc_code: str, clauses: dict, rep: Report):
    where = path.name
    data = load_json(path, rep)
    if data is None:
        return None
    if not check_fields(data, TOP_FIELDS, TOP_OPTIONAL, where, rep):
        return None

    # ---- 顶层取值
    if not re.fullmatch(r"[A-Z][A-Z_]*", data["scene_type"]):
        rep.error(where, f"scene_type 应为大写下划线编码，实际为 {data['scene_type']}")
    elif data["scene_type"] not in KNOWN_SCENES:
        rep.warn(where, f"scene_type={data['scene_type']} 不在首期场景编码中，扩展前须先在 sys_dict 追加")
    if data["post_id"] not in POST_IDS:
        rep.error(where, f"post_id 应为 1/2/3（_约定 sys_post），实际为 {data['post_id']}")
    if not 0 <= data["pass_score"] <= 100:
        rep.error(where, "pass_score 应在 0～100")
    if data["version"] < 1:
        rep.error(where, "version 应 ≥ 1")
    if data["status"] not in SCRIPT_STATUS:
        rep.error(where, f"status 应为 {sorted(SCRIPT_STATUS)} 之一")

    # ---- 文件名与 _约定 固定编号
    fm = re.match(r"^(\d+)-(.+)\.json$", path.name)
    if not fm:
        rep.warn(where, "文件名建议为“<剧本编号>-<标题>.json”")
    else:
        sid, ftitle = int(fm.group(1)), fm.group(2)
        if ftitle != data["title"]:
            rep.warn(where, f"文件名中的标题“{ftitle}”与 title“{data['title']}”不一致")
        fixed = FIXED_SCRIPTS.get(sid)
        if fixed:
            for k, v in {**fixed, **FIXED_COMMON}.items():
                if data.get(k) != v:
                    rep.error(where, f"与 _约定 剧本 {sid} 固定编号不符：{k} 应为 {v!r}，实际为 {data.get(k)!r}")

    # ---- rubric（COMMUNICATION 25 分）
    rubric_total = Fraction(0)
    if not data["rubric"]:
        rep.error(where, "rubric 不能为空")
    for i, r in enumerate(data["rubric"], 1):
        if check_fields(r, RUBRIC_FIELDS, [], f"{where} rubric[{i}]", rep):
            if r["score"] <= 0:
                rep.error(f"{where} rubric[{i}]", "score 应为正数")
            rubric_total += Fraction(str(r["score"]))
    if data["rubric"] and rubric_total != RUBRIC_TOTAL:
        rep.error(where, f"rubric 各项 score 之和应为 {RUBRIC_TOTAL}（沟通用语分满分），实际为 {fmt(rubric_total)}")

    # ---- 节点
    nodes = data["nodes"]
    if not nodes:
        rep.error(where, "nodes 不能为空")
        return None
    action_codes: dict[str, str] = {}
    violation_codes: dict[str, str] = {}
    bindings: list[tuple[str, str]] = []  # (clause_code, 说明)
    nodes_ok = True
    for idx, node in enumerate(nodes, 1):
        nw = f"{where} 节点[{idx}]"
        if not check_fields(node, NODE_FIELDS, NODE_OPTIONAL, nw, rep):
            nodes_ok = False
            continue
        nw = f"{where} 节点 {node['seq']}“{node['title']}”"
        if node["seq"] != idx:
            rep.error(nw, f"seq 应从 1 连续编号，此处应为 {idx}")
        if node["ai_role"] not in AI_ROLES:
            rep.error(nw, f"ai_role 应为 PASSENGER 或 DISPATCHER，实际为 {node['ai_role']}")
        if len(node["opening_line"]) > LINE_MAX:
            rep.error(nw, f"opening_line 超过 {LINE_MAX} 字（{len(node['opening_line'])} 字）")
        if node["max_turns"] < 1:
            rep.error(nw, "max_turns 应 ≥ 1")
        if "preset_lines" not in node:
            rep.warn(nw, "缺少 preset_lines（drill_node.preset_lines 非空，导入前须补齐）")
        else:
            if not node["preset_lines"]:
                rep.error(nw, "preset_lines 不能为空数组")
            for j, line in enumerate(node["preset_lines"], 1):
                if not type_ok(line, "str"):
                    rep.error(nw, f"preset_lines[{j}] 应为非空字符串")
                elif len(line) > LINE_MAX:
                    rep.error(nw, f"preset_lines[{j}] 超过 {LINE_MAX} 字")

        # -- 关键动作
        node_actions = {}
        if not node["key_actions"]:
            rep.error(nw, "key_actions 不能为空")
        for j, a in enumerate(node["key_actions"], 1):
            aw = f"{nw} key_actions[{j}]"
            if not check_fields(a, ACTION_FIELDS, [], aw, rep):
                nodes_ok = False
                continue
            aw = f"{nw} {a['code']}"
            if not re.fullmatch(r"A\d{2}", a["code"]):
                rep.error(aw, "动作编码应为 A + 两位数字")
            if a["code"] in action_codes:
                rep.error(aw, f"动作编码与{action_codes[a['code']]}重复（剧本内须唯一）")
            action_codes[a["code"]] = nw
            node_actions[a["code"]] = a
            if a["dimension"] not in ACTION_DIMENSIONS:
                rep.error(aw, f"dimension 只能是 SAFETY/REPORT/TIMELINESS，实际为 {a['dimension']}")
            if a["weight"] <= 0:
                rep.error(aw, "weight 应为正数")
            if not 1 <= a["expect_turn"] <= node["max_turns"]:
                rep.error(aw, f"expect_turn 应在 1～max_turns（{node['max_turns']}）之间")
            kw = a["keywords"]
            if not kw or not all(isinstance(g, list) and g and all(type_ok(k, "str") for k in g) for g in kw):
                rep.error(aw, "keywords 应为非空的二维字符串数组（组间“且”、组内“或”）")
            else:
                for g in kw:
                    if len(set(g)) != len(g):
                        rep.warn(aw, f"keywords 组内有重复词：{g}")
            check_clause(a["clause_code"], doc_code, clauses, aw, rep)
            bindings.append((a["clause_code"], f"《{data['title']}》{a['code']} {a['name']}"))
        required_here = [c for c, a in node_actions.items() if a["required"]]
        if node["key_actions"] and not required_here:
            rep.error(nw, "每个节点至少要有 1 个必做动作（required=true），否则状态机无法判定推进")

        # -- 违规动作
        node_violations = {}
        for j, v in enumerate(node["violations"], 1):
            vw = f"{nw} violations[{j}]"
            if not check_fields(v, VIOLATION_FIELDS, [], vw, rep):
                nodes_ok = False
                continue
            vw = f"{nw} {v['code']}"
            if not re.fullmatch(r"V\d{2}", v["code"]):
                rep.error(vw, "违规编码应为 V + 两位数字")
            if v["code"] in violation_codes:
                rep.error(vw, f"违规编码与{violation_codes[v['code']]}重复（剧本内须唯一）")
            violation_codes[v["code"]] = nw
            node_violations[v["code"]] = v
            if v["dimension"] not in VIOLATION_DIMENSIONS:
                rep.error(vw, "违规 dimension 只能是 SAFETY 或 REPORT（6.3.4 中扣分 P_d 只进入这两维公式，TIMELINESS 公式无违规项）")
            if v["penalty"] <= 0:
                rep.error(vw, "penalty 应为正数")
            elif v["penalty"] > RULE_FULL:
                rep.warn(vw, f"penalty 超过单维满分 {RULE_FULL}")
            check_clause(v["clause_code"], doc_code, clauses, vw, rep)
            bindings.append((v["clause_code"], f"《{data['title']}》{v['code']} {v['name']}（违规）"))

        # -- 剧情树选项：1 个规范项 + 2～3 个干扰项
        check_options(node, node_actions, node_violations, required_here, nw, rep)

    if not nodes_ok:
        return None

    # ---- 剧本级：维度覆盖、轮数
    req = required_actions(data)
    by_dim = {d: [a["code"] for _, a in req if a["dimension"] == d] for d in ACTION_DIMENSIONS}
    for d in RATIO_DIMENSIONS:
        if not by_dim[d]:
            rep.error(where, f"{d} 维度没有必做动作，公式 25×H_d÷W_d 的 W_d 为 0")
    w_all = sum(Fraction(a["weight"]) for _, a in req)
    if w_all <= 0:
        rep.error(where, "必做动作权重和为 0，TIMELINESS 无法计算")
    if data["max_total_turns"] < len(nodes):
        rep.error(where, f"max_total_turns（{data['max_total_turns']}）小于节点数（{len(nodes)}）")
    turns_sum = sum(n["max_turns"] for n in nodes)
    if turns_sum > data["max_total_turns"]:
        rep.warn(where, f"各节点 max_turns 之和 {turns_sum} 超过 max_total_turns {data['max_total_turns']}，末节点可能被总轮数截断")

    # ---- G2：站台门剧本第 3 节点必做“客运广播安抚”
    if data["scene_type"] == "PSD_ENTRAPMENT":
        n3 = nodes[2] if len(nodes) >= 3 else None
        if not n3 or not any(a["name"] == "客运广播安抚" and a["required"] for a in n3["key_actions"]):
            rep.error(where, "G2 要求“客运广播安抚”为第 3 节点必做动作，未找到")

    summary = {
        "data": data,
        "bindings": bindings,
        "by_dim": by_dim,
        "w_all": w_all,
        "dim_weights": {d: sum(Fraction(a["weight"]) for _, a in req if a["dimension"] == d) for d in ACTION_DIMENSIONS},
    }
    return summary


def check_clause(code: str, doc_code: str, clauses: dict, where: str, rep: Report) -> None:
    if not re.fullmatch(rf"{re.escape(doc_code)}-\d+\.\d+", code):
        rep.error(where, f"clause_code 格式应为 {doc_code}-X.Y，实际为 {code}")
    elif code not in clauses:
        rep.error(where, f"clause_code {code} 在预案中不存在")


def check_options(node, node_actions, node_violations, required_here, nw, rep: Report) -> None:
    opts = node["fallback_options"]
    if not 3 <= len(opts) <= 4:
        rep.error(nw, f"fallback_options 应为 1 个规范项 + 2～3 个干扰项（共 3～4 个），实际 {len(opts)} 个")
    ids, valid = set(), []
    for k, o in enumerate(opts, 1):
        ow = f"{nw} 选项[{k}]"
        if not check_fields(o, OPTION_FIELDS, [], ow, rep):
            continue
        ow = f"{nw} 选项 {o['id']}"
        if o["id"] in ids:
            rep.error(ow, "选项 id 重复")
        ids.add(o["id"])
        for c in o["action_codes"]:
            if c not in node_actions:
                rep.error(ow, f"action_codes 中的 {c} 不是本节点的关键动作")
        for c in o["violation_codes"]:
            if c not in node_violations:
                rep.error(ow, f"violation_codes 中的 {c} 不是本节点的违规动作")
        if len(set(o["action_codes"])) != len(o["action_codes"]) or len(set(o["violation_codes"])) != len(o["violation_codes"]):
            rep.error(ow, "action_codes / violation_codes 有重复编码")
        valid.append(o)

    canonical = [o for o in valid if set(required_here) <= set(o["action_codes"]) and not o["violation_codes"]]
    if len(canonical) != 1:
        ids_txt = "、".join(o["id"] for o in canonical) or "无"
        rep.error(nw, f"剧情树须恰有 1 个规范项（含本节点全部必做动作且无违规），实际 {len(canonical)} 个：{ids_txt}")
        return
    canon = canonical[0]
    distractors = [o for o in valid if o is not canon]
    if not 2 <= len(distractors) <= 3:
        rep.error(nw, f"干扰项应为 2～3 个，实际 {len(distractors)} 个")
    base = len(canon["text"])
    lo, hi = OPTION_LEN_RATIO
    for o in distractors:
        ratio = len(o["text"]) / base
        if not lo <= ratio <= hi:
            rep.error(f"{nw} 选项 {o['id']}", f"与规范项长度相差过大（{len(o['text'])} 字 / {base} 字 = {ratio:.2f}，应在 {lo}～{hi}）")

    # 关键词一致性：AI 模式降级为关键词匹配时，规范项原文必须能被识别为其声明的动作
    for o in valid:
        matched = {c for c, a in node_actions.items() if action_matched(o["text"], a["keywords"])}
        declared = set(o["action_codes"])
        ow = f"{nw} 选项 {o['id']}"
        if o is canon:
            missing = declared - matched
            if missing:
                rep.error(ow, f"规范项原文用关键词匹配识别不出 {sorted(missing)}，请调整 keywords 或选项文字")
        else:
            if declared - matched:
                rep.warn(ow, f"干扰项声明了 {sorted(declared - matched)}，但关键词匹配识别不出")
        extra = matched - declared
        if extra:
            rep.warn(ow, f"关键词匹配会识别出未声明的动作 {sorted(extra)}，剧情树与文字模式结果可能不一致")
    used_v = {c for o in distractors for c in o["violation_codes"]}
    for c in node_violations:
        if c not in used_v:
            rep.warn(nw, f"违规 {c} 没有出现在任何干扰项中，剧情树模式无法触发")


# ---------------------------------------------------------------- 规划文档口径核对（剧本 1）
PSD_EXPECTED_ACTIONS = {
    # code: (节点, 名称, 维度, 权重, expect_turn, clause_code 或 None)  —— 表 6-3、10.5 节、6.3.1 示例
    "A01": (1, "按紧急停车", "SAFETY", 10, 1, None),
    "A02": (1, "确认人员状态", "SAFETY", 10, 2, None),
    "A03": (2, "规范报告站名、上下行、门号", "REPORT", 10, 1, "YA01-3.2"),
    "A04": (2, "报告已采取措施并请示", "REPORT", 10, 2, "YA01-3.2"),
    "A05": (3, "处置完毕报告", "REPORT", 5, 1, None),
    "A06": (3, "客运广播安抚", "SAFETY", 5, 2, "YA01-3.5"),
}
PSD_NODE2 = {
    "title": "上报行调",
    "ai_role": "DISPATCHER",
    "max_turns": 4,
    "opening_line": "明德路站，行调收到，什么情况？请报告。",
    "A03_keywords": [["明德路"], ["上行", "下行"], ["号门", "号站台门"]],
    "A04_keywords": [["紧停", "紧急停车"], ["请示", "请指示"]],
    "V02": ("未经行调同意擅自取消紧停", 5, "SAFETY", "YA01-3.4"),
    "options": {
        "O1": ("明德路站上行7号门夹包，已按紧停，人员安全，请指示。", ["A03", "A04"], []),
        "O2": ("明德路站站台有点情况，正在处理，稍后再详细报告。", [], []),
        "O3": ("上行7号门夹的包已经拉出，我先取消紧停让车走。", [], ["V02"]),
    },
}


def check_psd_against_plan(summary, rep: Report) -> None:
    data = summary["data"]
    where = "规划口径核对（剧本 1）"
    acts = {a["code"]: (n["seq"], a) for n in data["nodes"] for a in n["key_actions"]}
    req_codes = {c for c, (_, a) in acts.items() if a["required"]}
    if req_codes != set(PSD_EXPECTED_ACTIONS):
        rep.error(where, f"必做动作应恰为 A01～A06（10.5 节权重和 50），实际为 {sorted(req_codes)}")
    for code, (seq, name, dim, w, et, clause) in PSD_EXPECTED_ACTIONS.items():
        if code not in acts:
            continue
        nseq, a = acts[code]
        got = (nseq, a["name"], a["dimension"], a["weight"], a["expect_turn"])
        if got != (seq, name, dim, w, et):
            rep.error(where, f"{code} 应为 节点{seq}/{name}/{dim}/权重{w}/expect_turn {et}，实际为 {got}")
        if clause and a["clause_code"] != clause:
            rep.error(where, f"{code} 的 clause_code 应为 {clause}（规划文档示例），实际为 {a['clause_code']}")
    if summary["w_all"] != 50:
        rep.error(where, f"必做动作权重和应为 50，实际为 {fmt(summary['w_all'])}")
    n2 = data["nodes"][1]
    for k in ("title", "ai_role", "max_turns", "opening_line"):
        if n2[k] != PSD_NODE2[k]:
            rep.error(where, f"第 2 节点 {k} 与 6.3.1 示例不一致")
    a2 = {a["code"]: a for a in n2["key_actions"]}
    if a2.get("A03", {}).get("keywords") != PSD_NODE2["A03_keywords"]:
        rep.error(where, "A03 keywords 与 6.3.1 示例不一致")
    if a2.get("A04", {}).get("keywords") != PSD_NODE2["A04_keywords"]:
        rep.error(where, "A04 keywords 与 6.3.1 示例不一致")
    v2 = {v["code"]: v for v in n2["violations"]}.get("V02")
    if not v2 or (v2["name"], v2["penalty"], v2["dimension"], v2["clause_code"]) != PSD_NODE2["V02"]:
        rep.error(where, "V02 与 6.3.1 示例不一致")
    opts = {o["id"]: o for o in n2["fallback_options"]}
    for oid, (text, ac, vc) in PSD_NODE2["options"].items():
        o = opts.get(oid)
        if not o or (o["text"], o["action_codes"], o["violation_codes"]) != (text, ac, vc):
            rep.error(where, f"第 2 节点选项 {oid} 与 6.3.1 示例不一致")

    # 用参考实现复算规划文档中的两个算例
    cases = [
        (
            "6.3.4 算例（触发 V02、A02 晚 1 轮、A04 晚 2 轮、漏做 A06）",
            {"A01": 1, "A02": 3, "A03": 1, "A04": 4, "A05": 1, "A06": None}, ["V02"],
            {"SAFETY": 15, "REPORT": 25, "TIMELINESS": 18, "RULE": 58}, (20, 2, 76), None,
        ),
        (
            "10.5 练习记录 1840（漏做 A06、A03 晚 1 轮）",
            {"A01": 1, "A02": 2, "A03": 2, "A04": 2, "A05": 1, "A06": None}, [],
            {"SAFETY": 20, "REPORT": 25, "TIMELINESS": 21, "RULE": 66}, (21, 2, 85),
            [("SAFETY", Fraction(5), "A06", "YA01-3.5"), ("TIMELINESS", Fraction(5, 2), "A06", "YA01-3.5"),
             ("TIMELINESS", Fraction(3, 2), "A03", "YA01-3.2")],
        ),
    ]
    for title, hits, trig, expect, (ai, extra, final_expect), expect_ded in cases:
        scores, deds = rule_scores(data, hits, trig)
        got = {k: scores[k] for k in expect}
        final = final_score(scores["RULE"], ai, extra)
        ok = all(got[k] == v for k, v in expect.items()) and final == final_expect
        if expect_ded is not None:
            got_ded = sorted((d, p, c, cl) for d, p, c, _, cl in deds)
            ok = ok and got_ded == sorted(expect_ded)
        line = (f"{title}：SAFETY {fmt(scores['SAFETY'])}、REPORT {fmt(scores['REPORT'])}、"
                f"TIMELINESS {fmt(scores['TIMELINESS'])}，规则分 {fmt(scores['RULE'])}；"
                f"+AI {ai} − 额外扣分 {extra} = {fmt(final)}")
        if ok:
            rep.info(f"[一致] {line}")
        else:
            rep.error(where, f"复算与规划文档不一致：{line}；期望 {expect}、总分 {final_expect}")


def demo_scores(summary, rep: Report) -> None:
    data = summary["data"]
    req = required_actions(data)
    all_canon = {a["code"]: 1 for _, a in req}  # 剧情树每节点首轮选规范项：全部第 1 轮命中
    s1, _ = rule_scores(data, all_canon)
    s0, _ = rule_scores(data, {})
    rep.info(f"每节点首轮选规范项：规则分 {fmt(s1['RULE'])}；全部未做：规则分 {fmt(s0['RULE'])}")


# ---------------------------------------------------------------- 绑定表
def bindings_table(clauses: dict, summaries: list) -> str:
    bound: dict[str, list[str]] = {}
    for s in summaries:
        for code, desc in s["bindings"]:
            bound.setdefault(code, []).append(desc)
    lines = ["| 条款编码 | 条款标题 | 绑定的剧本动作 / 违规 |", "|:---|:---|:---|"]
    for code, (_, title, _) in clauses.items():
        descs = sorted(bound.get(code, []), key=lambda t: (t.split("》")[0], "（违规）" in t, t))
        lines.append(f"| {code} | {title} | {'；'.join(descs) or '—'} |")
    return "\n".join(lines)


def write_bindings(plan_path: Path, table: str) -> bool:
    text = plan_path.read_text(encoding="utf-8")
    begin, end = "<!-- BINDINGS:BEGIN -->", "<!-- BINDINGS:END -->"
    if begin not in text or end not in text:
        return False
    head, _, rest = text.partition(begin)
    _, _, tail = rest.partition(end)
    plan_path.write_text(f"{head}{begin}\n{table}\n{end}{tail}", encoding="utf-8")
    return True


# ---------------------------------------------------------------- 主程序
def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="校验演练剧本 JSON（规划文档 V2.2 第六、九章口径）")
    ap.add_argument("scripts", nargs="*", type=Path, help="剧本 JSON 路径，缺省为本目录全部 *.json")
    ap.add_argument("--plan", type=Path, default=DEFAULT_PLAN, help="教学模拟预案 Markdown 路径")
    ap.add_argument("--bindings", action="store_true", help="打印条款—剧本绑定表（Markdown）")
    ap.add_argument("--write-bindings", action="store_true", help="把绑定表写回预案附录 A 的标记区间")
    args = ap.parse_args(argv)

    paths = args.scripts or sorted(HERE.glob("*.json"))
    if not paths:
        print("未找到剧本 JSON", file=sys.stderr)
        return 2
    for p in [args.plan, *paths]:
        if not p.is_file():
            print(f"文件不存在：{p}", file=sys.stderr)
            return 2

    total = Report()
    plan_rep = Report()
    doc_code, clauses = parse_plan(args.plan, plan_rep)
    print(f"预案：{args.plan.name}  文档编码 {doc_code}  条款 {len(clauses)} 条")
    for line in plan_rep.errors + plan_rep.warnings:
        print("  " + line)
    total.extend(plan_rep)
    if doc_code is None:
        return 1

    summaries = []
    for p in paths:
        rep = Report()
        summary = validate_script(p, doc_code, clauses, rep)
        if summary:
            d = summary["data"]
            print(f"\n剧本：{p.name}  《{d['title']}》 scene_type={d['scene_type']} post_id={d['post_id']} "
                  f"version={d['version']} {d['status']}")
            dw = summary["dim_weights"]
            print(f"  节点 {len(d['nodes'])} 个；必做动作 SAFETY {summary['by_dim']['SAFETY']}（权重 {fmt(dw['SAFETY'])}）、"
                  f"REPORT {summary['by_dim']['REPORT']}（权重 {fmt(dw['REPORT'])}）、"
                  f"TIMELINESS 维度动作 {summary['by_dim']['TIMELINESS'] or '无'}；"
                  f"TIMELINESS 按全部必做动作计算，W = {fmt(summary['w_all'])}")
            if d["scene_type"] == "PSD_ENTRAPMENT":
                check_psd_against_plan(summary, rep)
            demo_scores(summary, rep)
            summaries.append(summary)
        else:
            print(f"\n剧本：{p.name}（结构错误，未继续深入校验）")
        for line in rep.infos:
            print(line)
        for line in rep.errors + rep.warnings:
            print("  " + line)
        print(f"  结果：{'通过' if not rep.errors else '未通过'}（错误 {len(rep.errors)}，警告 {len(rep.warnings)}）")
        total.extend(rep)

    if (args.bindings or args.write_bindings) and summaries:
        table = bindings_table(clauses, summaries)
        if args.bindings:
            print("\n" + table)
        if args.write_bindings:
            if total.errors:
                print("\n存在错误，未写回绑定表", file=sys.stderr)
            elif write_bindings(args.plan, table):
                print(f"\n已把绑定表写回 {args.plan.name} 附录 A")
            else:
                print("\n预案中缺少 BINDINGS 标记，未写回", file=sys.stderr)

    print(f"\n总计：错误 {len(total.errors)}，警告 {len(total.warnings)} —— {'全部通过' if not total.errors else '未通过'}")
    return 1 if total.errors else 0


if __name__ == "__main__":
    sys.exit(main())

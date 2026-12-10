"""生成第三章的实体属性图（陈氏表示法：矩形为实体，椭圆为属性，菱形为联系，主键加下划线），
输出 draw.io 源文件到 docs/diagrams/drawio/，并用本机 draw.io 导出 PNG 到 docs/diagrams/。
属性与 sql/schema.sql 一致：外键在概念模型中由联系表示，不画在属性图里；1:N 联系的属性并入 N 端实体；
各表通用的 update_time、deleted 字段省略。用法：python3 docs/diagrams/src/er_attributes.py
"""
import html, math, os, subprocess
HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.dirname(HERE)
DRAWIO = '/Applications/draw.io.app/Contents/MacOS/draw.io'
ENT = 'rounded=0;whiteSpace=wrap;html=1;fillColor=#EAF1FB;strokeColor=#333333;fontSize=19;fontStyle=1;'
REL = 'rhombus;whiteSpace=wrap;html=1;fillColor=#FFFFFF;strokeColor=#333333;fontSize=18;'
ATT = 'ellipse;whiteSpace=wrap;html=1;fillColor=#FFFFFF;strokeColor=#333333;fontSize=18;'
LINE = 'endArrow=none;html=1;strokeColor=#333333;fontSize=14;labelBackgroundColor=#FFFFFF;fontSize=17;'
GAP = 12


def width(t): return max(96, 19 * len(t) + 34)


class Cluster:
    """一个中心图形（实体或联系）加一圈属性椭圆；side 为左右两侧要连到其他实体的联系，留出空位"""
    def __init__(self, name, attrs, kind='E', side=None):
        self.name, self.kind, self.side = name, kind, side or []
        self.attrs = [(a[:-1], True) if a.endswith('*') else (a, False) for a in attrs]
        self.w, self.h = (150, 56) if kind == 'E' else (136, 74)
        self.layout()

    def layout(self):
        n = len(self.attrs); ws = [width(a) for a, _ in self.attrs]; H = 46
        if n == 0: self.pos = []; self.box = (-self.w / 2, -self.h / 2, self.w / 2, self.h / 2); return
        if self.side:                                           # 联系：属性放在上下两侧的扇区，左右留给实体连线
            arcs = [(-160, -20), (20, 160)]
        else:
            arcs = [(-90, 270)]
        span = sum(b - a for a, b in arcs); ang = []
        for k in range(n):
            t = (k + 0.5) * span / n
            for a, b in arcs:
                if t <= b - a: ang.append(math.radians(a + t)); break
                t -= b - a
        rx, ry = self.w / 2 + max(ws) / 2 + 30, self.h / 2 + 60
        while True:
            pos = [(rx * math.cos(t), ry * math.sin(t)) for t in ang]
            boxes = [(x - w / 2, y - H / 2, x + w / 2, y + H / 2) for (x, y), w in zip(pos, ws)]
            core = (-self.w / 2 - 25, -self.h / 2 - 25, self.w / 2 + 25, self.h / 2 + 25)
            bad = any(over(boxes[i], boxes[j]) for i in range(n) for j in range(i + 1, n)) or any(over(b, core) for b in boxes)
            if not bad: break
            rx += 8; ry += 5
        self.pos = list(zip(pos, ws))
        xs = [b[0] for b in boxes] + [b[2] for b in boxes] + [-self.w / 2, self.w / 2]
        ys = [b[1] for b in boxes] + [b[3] for b in boxes] + [-self.h / 2, self.h / 2]
        self.box = (min(xs), min(ys), max(xs), max(ys))


def over(a, b): return not (a[2] + GAP <= b[0] or b[2] + GAP <= a[0] or a[3] + GAP <= b[1] or b[3] + GAP <= a[1])


class Diagram:
    def __init__(self, name): self.name, self.cells, self.n = name, [], 0

    def nid(self): self.n += 1; return f'c{self.n}'

    def vertex(self, text, style, x, y, w, h, underline=False):
        i = self.nid(); st = style + ('fontStyle=4;' if underline else '')
        self.cells.append(f'<mxCell id="{i}" value="{html.escape(text)}" style="{st}" vertex="1" parent="1"><mxGeometry x="{x - w / 2:.0f}" y="{y - h / 2:.0f}" width="{w:.0f}" height="{h:.0f}" as="geometry"/></mxCell>')
        return i

    def edge(self, a, b, label=''):
        i = self.nid()
        self.cells.append(f'<mxCell id="{i}" value="{html.escape(label)}" style="{LINE}" edge="1" parent="1" source="{a}" target="{b}"><mxGeometry relative="1" as="geometry"/></mxCell>')

    def cluster(self, c, cx, cy):
        center = self.vertex(c.name, ENT if c.kind == 'E' else REL, cx, cy, c.w, c.h)
        for ((x, y), w), (a, pk) in zip(c.pos, c.attrs):
            self.edge(self.vertex(a, ATT, cx + x, cy + y, w, 46, pk), center)
        return center

    def relation(self, c, cx, cy):
        """实体A —(左基数)— 联系(带属性) —(右基数)— 实体B，横向排开"""
        d = self.cluster(c, cx, cy); off = max(c.box[2], 150) + 120
        (la, lc), (rb, rc) = c.side
        a = self.vertex(la, ENT, cx - off, cy, 150, 56); b = self.vertex(rb, ENT, cx + off, cy, 150, 56)
        self.edge(a, d, lc); self.edge(d, b, rc)
        return (cx - off - 75, cy + c.box[1], cx + off + 65, cy + c.box[3])

    def save(self):
        xml = f'<mxfile host="drawio"><diagram name="{html.escape(self.name)}"><mxGraphModel><root><mxCell id="0"/><mxCell id="1" parent="0"/>{"".join(self.cells)}</root></mxGraphModel></diagram></mxfile>'
        src = os.path.join(OUT, 'drawio', self.name + '.drawio'); png = os.path.join(OUT, self.name + '.png')
        open(src, 'w', encoding='utf-8').write(xml)
        subprocess.run([DRAWIO, '-x', '-f', 'png', '-s', '2', '-b', '16', '-o', png, src], check=True, capture_output=True)
        print('导出', png)


def rows(name, layout, row_gap=40, col_gap=60):
    """layout：每行若干 Cluster；同一行按包围盒并排，各行水平居中"""
    d = Diagram(name); y = 0; widths = []
    for row in layout:
        widths.append(sum((c.box[2] - c.box[0]) + (2 * (max(c.box[2], 150) + 120 + 75) - (c.box[2] - c.box[0]) if c.side else 0) for c in row) + col_gap * (len(row) - 1))
    W = max(widths)
    for row, rw in zip(layout, widths):
        x = (W - rw) / 2; top = min(c.box[1] for c in row); hgt = max(c.box[3] for c in row) - top
        for c in row:
            if c.side:
                half = max(c.box[2], 150) + 120 + 75; d.relation(c, x + half, y - top); x += 2 * half + col_gap
            else:
                d.cluster(c, x - c.box[0], y - top); x += c.box[2] - c.box[0] + col_gap
        y += hgt + row_gap
    d.save()


E_ = Cluster
rows('3-2-用户与组织实体属性图', [
    [E_('部门', ['部门ID*', '部门名称', '部门类型', '排序号', '创建时间']), E_('岗位', ['岗位ID*', '岗位编码', '岗位名称', '证书有效月数', '理论及格线', '演练及格线'])],
    [E_('用户', ['用户ID*', '用户名', '密码', '姓名', '工号', '入职日期', '手机号', '账号状态', '登录失败次数', '锁定截止时间', '创建时间']), E_('角色', ['角色ID*', '角色编码', '角色名称', '数据范围', '角色状态'])]])
rows('3-3-培训计划与资格证实体属性图', [
    [E_('培训计划', ['计划ID*', '计划名称', '报名开始时间', '报名截止时间', '计划状态']), E_('资格证', ['证书ID*', '证书编号', '签发日期', '到期日期', '证书状态', '吊销原因'])],
    [E_('报名', ['报名ID*', '申请时间', '审批状态', '审批人', '驳回原因'], 'R', [('用户', 'M'), ('培训计划', 'N')])],
    [E_('包含', ['用途'], 'R', [('培训计划', 'M'), ('演练剧本', 'N')])]])
rows('3-4-演练剧本与剧情节点实体属性图', [
    [E_('演练剧本', ['剧本ID*', '剧本名称', '场景类型', '事实卡', '评分细则', '及格线', '总轮数上限', '版本号', '剧本状态'])],
    [E_('剧情节点', ['节点ID*', '节点序号', '节点标题', 'AI扮演角色', '开场台词', '关键动作', '违规动作', '剧情树选项', '最大轮数'])]])
rows('3-5-演练记录实体属性图', [
    [E_('演练记录', ['记录ID*', '剧本版本号', '演练用途', '演练模式', '考核次序', '记录状态', '规则分', 'AI沟通分', 'AI评分状态', '额外扣分', '总分', '分项得分', '扣分明细', '降级节点序号', '确认时间', '开始时间', '结束时间'])]])
rows('3-6-考试与答卷实体属性图', [
    [E_('考试', ['考试ID*', '考试名称', '开始时间', '结束时间', '考试状态', '及格线', '切屏上限'])],
    [E_('答卷', ['答卷ID*', '答卷状态', '开考时间', '截止时间', '交卷时间', '交卷方式', '切屏次数', '客观题得分', '主观题得分', '总分', '是否及格', '是否发布'])]])
rows('3-7-试卷与题目实体属性图', [
    [E_('试卷', ['试卷ID*', '试卷名称', '组卷方式', '组卷规则', '总分', '及格线', '考试时长', '试卷状态'])],
    [E_('题目', ['题目ID*', '题型', '题干', '选项', '标准答案', '解析', '得分要点', '难度', '来源', '出处原文', '审核状态', '驳回原因', '创建时间'])],
    [E_('组成', ['分值', '题序'], 'R', [('试卷', 'M'), ('题目', 'N')])]])
rows('3-8-知识点与规章切片实体属性图', [
    [E_('知识点', ['知识点ID*', '知识点名称', '适用岗位', '排序号']), E_('规章切片', ['切片ID*', '条款编码', '所属章节', '条号', '页码', '条文内容', '场景标签', '向量', '创建时间'])]])

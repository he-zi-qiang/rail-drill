"""M1/M2 接口端到端测试（第 14 周）。前置：scripts/dev-db.sh start && init，后端已启动在 8080。
用法：python3 scripts/e2e_m1m2.py   结果同时写入 docs/test/第14周-接口联调记录.md
"""
import json, os, sys, urllib.request, uuid, datetime

BASE = 'http://localhost:8080'
LOG = []
PASS = FAIL = 0


NAMES = {11: 'stu01', 12: 'stu02', 13: 'stu03', 14: 'stu04', 15: 'stu05', 2: 'train01', 3: 'teacher01'}
TOKENS = {}


def token(user):
    if user not in TOKENS:
        req = urllib.request.Request(BASE + '/api/auth/login', method='POST', headers={'Content-Type': 'application/json'},
                                     data=json.dumps({'username': NAMES[user], 'password': 'Rail@2026'}).encode())
        TOKENS[user] = json.loads(urllib.request.urlopen(req).read())['data']['token']
    return TOKENS[user]


def call(method, path, body=None, user=11, raw=False):
    req = urllib.request.Request(BASE + path, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token(user)})
    try:
        with urllib.request.urlopen(req) as r:
            text = r.read().decode()
            return (r.status, text) if raw else json.loads(text)
    except urllib.error.HTTPError as e:
        return (e.code, e.read().decode()) if raw else {'code': -e.code}


def sse(record_id, turn_no, text=None, option=None, client_id=None, user=14):
    body = {'clientTurnId': client_id or str(uuid.uuid4()), 'turnNo': turn_no, 'text': text, 'optionId': option}
    status, text_ = call('POST', f'/api/drill/records/{record_id}/turns', body, user, raw=True)
    events = {}
    reply = ''
    for block in text_.strip().split('\n\n'):
        ev = data = None
        for line in block.split('\n'):
            if line.startswith('event:'): ev = line[6:]
            if line.startswith('data:'): data = json.loads(line[5:]) if line[5:].startswith('{') else line[5:]
        if ev == 'delta': reply += data['text']
        elif ev: events[ev] = data
    events['reply'] = reply
    events['status'] = status
    return events


def check(tc, desc, ok, detail):
    global PASS, FAIL
    PASS += ok; FAIL += (not ok)
    LOG.append(f'| {tc} | {desc} | {detail} | {"通过" if ok else "**未通过**"} |')
    print(('PASS ' if ok else 'FAIL ') + tc, desc, '-', detail)


# 1. 练习演练完整流程（学员 14 孙悦）
r = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'PRACTICE'}, user=14)
rid = r['data']['recordId']
check('E2E-01', '开始练习演练', r['code'] == 0 and r['data']['node']['aiRole'] == 'PASSENGER', f"recordId={rid}，开场台词：{r['data']['node']['openingLine']}")
e = sse(rid, 1, '乘客您好，请不要拉拽，我已经按下紧急停车按钮。')
check('E2E-02', '第 1 轮识别关键动作', e['action']['hits'] == ['A01'], f"命中 {e['action']['hits']}；回复：{e['reply']}")
e = sse(rid, 2, '请问您受伤了吗？包卡在哪个位置？')
check('E2E-03', '节点 1 完成后进入节点 2', e['action']['hits'] == ['A02'] and e.get('state', {}).get('nodeSeq') == 2, f"命中 {e['action']['hits']}，进入节点 {e.get('state', {}).get('nodeSeq')}，回复：{e['reply']}")
e = sse(rid, 3, '我还没确认安全，先等等。')
check('E2E-04', '否定句不误判（“还没确认”）', e['action']['hits'] == [], f"命中 {e['action']['hits']}；回复：{e['reply']}")
e = sse(rid, 4, '行调，明德路站上行7号站台门夹包，已按紧停，人员安全，请指示。')
check('E2E-05', '规范报告命中 A03、A04', sorted(e['action']['hits']) == ['A03', 'A04'] and e.get('state', {}).get('nodeSeq') == 3, f"命中 {e['action']['hits']}，进入节点 {e.get('state', {}).get('nodeSeq')}")
cid = str(uuid.uuid4())
e = sse(rid, 5, '行调，明德路站上行7号门已关好，处置完毕。', client_id=cid)
check('E2E-06', '漏做客运广播时角色追问', e['action']['hits'] == ['A05'] and '广播' in e['reply'], f"回复：{e['reply']}")
e = sse(rid, 5, '行调，明德路站上行7号门已关好，处置完毕。', client_id=cid)
check('E2E-07', '同一 clientTurnId 重复提交被忽略', e['done'].get('duplicate') is True and e['done']['turnNo'] == 5, f"done={e['done']}")
e = sse(rid, 9, '乱序的轮次')
check('E2E-08', '轮次号不连续被拒绝', 'action' not in e, f"HTTP {e['status']}")
e = sse(rid, 6, '已进行客运广播，安抚站台乘客。')
check('E2E-09', '全部节点完成', e['action']['hits'] == ['A06'] and e['done']['finished'] is True, f"done={e['done']}，回复：{e['reply']}")
f = call('POST', f'/api/drill/records/{rid}/finish', user=14)
d = f['data']['dimensions']
# A01 节点1第1轮(期望1)按时；A02 第2轮(期望2)按时；A03、A04 节点2第2轮(期望1、2)：A03 晚1轮扣 10/50*25*0.3=1.5；
# A05 节点3第1轮按时；A06 节点3第2轮按时 → 时效 23.5，规则分 73.5
check('E2E-10', '结束演练并计算规则分', f['code'] == 0 and d == {'SAFETY': 25.0, 'REPORT': 25.0, 'TIMELINESS': 23.5} and f['data']['ruleScore'] == 73.5, f"dimensions={d}，ruleScore={f['data']['ruleScore']}")
rep = call('GET', f'/api/drill/records/{rid}/report', user=14)['data']
check('E2E-11', '评分报告含扣分与条款、对话回放', rep['aiScoreStatus'] == 'PENDING' and rep['deductions'][0]['clauseCode'] == 'YA01-3.2' and len(rep['replay']) == 3,
      f"扣分 {[(x['reason'], x['points'], x['clauseCode']) for x in rep['deductions']]}；回放节点数 {len(rep['replay'])}")
c = call('PUT', f'/api/drill/records/{rid}/confirm', {}, user=3)
check('E2E-12', 'AI 分待补时不能直接确认', c['code'] == 40005, f"code={c['code']}")
c = call('PUT', f'/api/drill/records/{rid}/confirm', {'aiScore': 20}, user=3)
check('E2E-13', '教员给出沟通分后算出总分', c['code'] == 0 and c['data']['finalScore'] == 93.5, f"{c.get('data')}")

# 2. 剧情树模式与违规
r2 = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'PRACTICE'}, user=15)['data']['recordId']
sse(r2, 1, '请您稍等一下', user=15)          # 未配置模型，第 1 轮后降级为剧情树
e = sse(r2, 2, option='O2', user=15)
check('E2E-14', '剧情树选项命中违规动作', e['action']['violations'] == ['V01'] and e['action']['hits'] == [], f"{e['action']}；回复：{e['reply']}")

# 3. 考核次数限制（学员 11 已有 1 次已确认考核）
a = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'ASSESS', 'planId': 1}, user=11)
check('E2E-15', '第 2 次考核可以开始', a['code'] == 0 and a['data']['attemptNo'] == 2, f"attemptNo={a.get('data', {}).get('attemptNo')}")
a = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'ASSESS', 'planId': 1}, user=11)
check('E2E-16', '第 3 次考核被拒绝', a['code'] == 40001, f"code={a['code']}")
a = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'ASSESS', 'planId': 2}, user=11)
check('E2E-17', '未报名的计划不能考核', a['code'] == 40003, f"code={a['code']}")

# 4. 教员确认学员 13 的考核成绩（演示数据中的 SCORED 记录 id=3）
c = call('PUT', '/api/drill/records/3/confirm', {}, user=3)
check('E2E-18', '确认已有 AI 分的考核成绩', c['code'] == 0 and c['data']['status'] == 'CONFIRMED' and c['data']['finalScore'] == 90.0, f"{c.get('data')}")

# 5. 资格评定
ev = call('POST', '/api/certificates/evaluate', {'planId': 1, 'userIds': [11, 12, 13, 14, 15]}, user=2)['data']
res = {x['userId']: (x['issued'], x.get('certNo') or x.get('reason')) for x in ev}
check('E2E-19', '资格评定：86 分发证', res[11][0] is True, f"张伟：{res[11][1]}")
check('E2E-20', '资格评定：79 分不发证', res[12] == (False, '演练成绩未达岗位及格线'), f"李娜：{res[12][1]}")
check('E2E-21', '资格评定：确认后 90 分发证', res[13][0] is True, f"王磊：{res[13][1]}")
check('E2E-22', '资格评定：理论不及格不发证', res[14] == (False, '理论考试未及格'), f"孙悦：{res[14][1]}")
check('E2E-23', '资格评定：理论 76、演练 83 发证', res[15][0] is True, f"周晨：{res[15][1]}")
ev = call('POST', '/api/certificates/evaluate', {'planId': 1, 'userIds': [11]}, user=2)['data']
check('E2E-24', '已持有有效证书不重复发证', ev[0]['issued'] is False and ev[0]['reason'] == '已持有该岗位的有效证书', ev[0].get('reason'))

# 6. 到期扫描、报名审批
s = call('POST', '/api/certificates/scan', user=2)['data']
check('E2E-25', '到期扫描（19 天后到期→即将到期，20 天前到期→已过期）', s == {'expiring': 1, 'expired': 1}, f"{s}")
ap = call('PUT', '/api/enrolls/6/audit', {'status': 'APPROVED'}, user=2)
check('E2E-26', '审批待审报名', ap['code'] == 0, f"{ap.get('data')}")
ap = call('PUT', '/api/enrolls/6/audit', {'status': 'REJECTED', 'rejectReason': 'x'}, user=2)
check('E2E-27', '已审批的报名不能再审', ap['code'] == 41004, f"code={ap['code']}")

out = os.path.join(os.path.dirname(__file__), '..', 'docs', 'test', 'M1M2-接口联调记录.md')
os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, 'w') as fp:
    fp.write(f'# M1/M2 接口联调记录\n\n执行时间：{datetime.datetime.now():%Y-%m-%d %H:%M}；环境：开发库（MariaDB，端口 3407）+ 后端 V1.0（未配置大模型 Key，AI 场景走降级）；脚本：`scripts/e2e_m1m2.py`\n\n')
    fp.write(f'结果：共 {PASS + FAIL} 项，通过 {PASS} 项，未通过 {FAIL} 项。\n\n| 编号 | 测试项 | 实际结果 | 结论 |\n|---|---|---|---|\n')
    fp.write('\n'.join(LOG) + '\n')
print(f'\n{PASS} passed, {FAIL} failed')
sys.exit(1 if FAIL else 0)

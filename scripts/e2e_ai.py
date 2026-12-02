"""AI 链路测试：后端指向本地模拟服务 scripts/mock_llm.py（DEEPSEEK_BASE_URL=http://127.0.0.1:9099）。"""
import json, urllib.request, uuid, time, sys
B = 'http://localhost:8080'; P = F = 0
def raw(m, p, b=None, tok=None):
    h = {'Content-Type': 'application/json'}
    if tok: h['Authorization'] = 'Bearer ' + tok
    r = urllib.request.Request(B + p, method=m, data=json.dumps(b).encode() if b is not None else None, headers=h)
    return urllib.request.urlopen(r).read().decode()
def call(m, p, b=None, tok=None): return json.loads(raw(m, p, b, tok))
def login(u): return call('POST', '/api/auth/login', {'username': u, 'password': 'Rail@2026'})['data']['token']
def events(text):
    out = {}; reply = ''
    for blk in text.strip().split('\n\n'):
        ev = data = None
        for line in blk.split('\n'):
            if line.startswith('event:'): ev = line[6:]
            if line.startswith('data:'): data = json.loads(line[5:])
        if ev == 'delta': reply += data['text']
        elif ev: out[ev] = data
    out['reply'] = reply; return out
def check(tc, desc, ok, detail):
    global P, F; P += ok; F += (not ok); print(('PASS ' if ok else 'FAIL ') + tc, desc, '-', detail)

s = login('stu05'); t = login('teacher01'); a = login('admin')
rid = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'PRACTICE'}, s)['data']['recordId']
e = events(raw('POST', f'/api/drill/records/{rid}/turns', {'clientTurnId': str(uuid.uuid4()), 'turnNo': 1, 'text': '我已经按下紧急停车按钮，请不要拉拽'}, s))
check('AI-01', '大模型识别关键动作（证据出自原话）', e['action']['hits'] == ['A01'], f"{e['action']}")
check('AI-02', '大模型生成角色台词', e['reply'] == '收到，请继续说明现场情况。' and 'fallback' not in e, e['reply'])
call('PUT', '/api/ai/config', {'ai.fault.primary': True}, a)
e = events(raw('POST', f'/api/drill/records/{rid}/turns', {'clientTurnId': str(uuid.uuid4()), 'turnNo': 2, 'text': '请问您受伤了吗'}, s))
logs = call('GET', '/api/ai/logs', tok=a)['data']
check('AI-03', '主模型故障时切换备用模型', any(l['status'] == 'FALLBACK' and l['provider'] == 'bailian' for l in logs[:3]), f"{[(l['provider'], l['status']) for l in logs[:3]]}")
call('PUT', '/api/ai/config', {'ai.fault.primary': False, 'ai.fault.all': True}, a)
rid2 = call('POST', '/api/drill/records', {'scriptId': 1, 'purpose': 'PRACTICE'}, s)['data']['recordId']
e = events(raw('POST', f'/api/drill/records/{rid2}/turns', {'clientTurnId': str(uuid.uuid4()), 'turnNo': 1, 'text': '我已经按下紧急停车按钮'}, s))
check('AI-04', '全部故障：关键词兜底识别并切换剧情树', e['action']['hits'] == ['A01'] and e.get('fallback', {}).get('mode') == 'TREE' and len(e['fallback']['options']) == 3, f"hits={e['action']['hits']}，fallback={bool(e.get('fallback'))}")
call('PUT', '/api/ai/config', {'ai.fault.all': False}, a)
for i, txt in enumerate(['请问您受伤了吗？包卡在哪个位置？', '行调，明德路站上行7号站台门夹包，已按紧停，人员安全，请指示。', '已进行客运广播安抚乘客，行调，门已关好，处置完毕。'], 2):
    raw('POST', f'/api/drill/records/{rid}/turns', {'clientTurnId': str(uuid.uuid4()), 'turnNo': i + 1, 'text': txt}, s)
call('POST', f'/api/drill/records/{rid}/finish', tok=s)
time.sleep(2)
rep = call('GET', f'/api/drill/records/{rid}/report', tok=s)['data']
extra = [d for d in rep['deductions'] if d['source'] == 'AI']
check('AI-05', '评分官给沟通分，丢弃越界与重复的条款引用', rep['aiScoreStatus'] == 'DONE' and float(rep['aiScore']) == 21 and len(extra) == 1 and float(rep['extraDeduction']) == 2,
      f"ai={rep['aiScore']}，额外扣分={[(d['reason'], d['clauseCode']) for d in extra]}，总分={rep['finalScore']}")
q = events(raw('POST', '/api/kb/qa/stream', {'question': '站台门夹人夹物时首先要做什么？'}, s))
check('AI-06', '规章问答带条款引用', '[S1]' in q['reply'] and q['citations'][0]['clauseCode'].startswith('YA01-3') and q['done']['mode'] == 'AI', q['reply'])
q = events(raw('POST', '/api/kb/qa/stream', {'question': '今天食堂吃什么'}, s))
check('AI-07', '库外问题拒答且不调用模型', q['done']['mode'] == 'REFUSED', q['reply'])
q = events(raw('POST', '/api/kb/qa/stream', {'question': '3.4 条是怎么规定的？'}, s))
check('AI-08', '按条号直查', q['citations'][0]['clauseCode'] == 'YA01-3.4', q['citations'][0]['content'])
task = call('POST', '/api/ai/question-tasks', {'kpId': 3, 'qType': 'SINGLE', 'count': 3, 'difficulty': 1}, t)['data']
for _ in range(20):
    time.sleep(0.5); task = call('GET', f"/api/ai/question-tasks/{task['id']}", tok=t)['data']
    if task['status'] in ('DONE', 'FAILED'): break
check('AI-09', 'AI 出题：出处原文不符的题被丢弃，其余待审核', task['status'] == 'DONE' and task['passedCount'] == 2, f"generated={task['generatedCount']}，passed={task['passedCount']}")
print(f'\n{P} passed, {F} failed'); sys.exit(1 if F else 0)

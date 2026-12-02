"""M6/M7 题库组卷与在线考试 端到端测试。前置：开发库已 init、后端已启动。"""
import json, urllib.request, sys
B = 'http://localhost:8080'; P = F = 0
def call(m, p, b=None, tok=None):
    h = {'Content-Type': 'application/json'}
    if tok: h['Authorization'] = 'Bearer ' + tok
    r = urllib.request.Request(B + p, method=m, data=json.dumps(b).encode() if b is not None else None, headers=h)
    return json.loads(urllib.request.urlopen(r).read())
def login(u): return call('POST', '/api/auth/login', {'username': u, 'password': 'Rail@2026'})['data']['token']
def check(tc, desc, ok, detail):
    global P, F; P += ok; F += (not ok); print(('PASS ' if ok else 'FAIL ') + tc, desc, '-', detail)

t = login('teacher01'); s = login('stu01'); s4 = login('stu04')
qs = call('GET', '/api/questions', tok=t)['data']
check('E2E-M6-01', '题目列表与筛选', len(qs) == 16 and len(call('GET', '/api/questions?source=AI&reviewStatus=PENDING', tok=t)['data']) == 2, f'共 {len(qs)} 题')
bad = call('POST', '/api/questions', {'qType': 'SINGLE', 'stem': 'x', 'options': '[{"key":"A","text":"a"},{"key":"B","text":"b"}]', 'answer': 'A,B', 'kpId': 3}, tok=t)
check('E2E-M6-02', '单选题两个答案被拒绝', bad['code'] == 10001, f"code={bad['code']}")
rp = call('POST', '/api/papers/random', {'title': '随机卷', 'rules': [{'qType': 'SINGLE', 'count': 3, 'score': 10}, {'qType': 'JUDGE', 'count': 2, 'score': 5}], 'passScore': 24, 'durationMin': 30}, tok=t)
check('E2E-M6-03', '随机组卷', rp['code'] == 0 and rp['data']['questionCount'] == 5 and rp['data']['totalScore'] == 40, f"{rp.get('data')}")
rp = call('POST', '/api/papers/random', {'title': '超量', 'rules': [{'qType': 'SINGLE', 'count': 20, 'score': 5}], 'passScore': 60, 'durationMin': 30}, tok=t)
check('E2E-M6-04', '题量不足时报错', rp['code'] == 30001, f"code={rp['code']}")
check('E2E-M6-05', '学员不能访问题库', call('GET', '/api/questions', tok=s)['code'] == 20003, '20003')

ex = call('GET', '/api/exams', tok=s)['data']
check('E2E-M7-01', '学员看到自己的考试', any(e['id'] == 2 for e in ex), f"{[(e['id'], e['recordStatus']) for e in ex]}")
v = call('POST', '/api/exams/2/start', tok=s)['data']
rid = v['recordId']
check('E2E-M7-02', '开考生成答卷（不含答案）', len(v['questions']) == 14 and 'correctAnswer' not in v['questions'][0], f"recordId={rid}，截止 {v['deadlineAt']}")
v2 = call('POST', '/api/exams/2/start', tok=s)['data']
check('E2E-M7-03', '重新进入题序不变', [q['questionId'] for q in v2['questions']] == [q['questionId'] for q in v['questions']], '题序一致')
key = {q['id']: q['answer'] for q in qs}
for q in v['questions']:
    ans = key[q['questionId']] if q['qType'] != 'SHORT' else '立即按下紧急停车按钮，确认乘客有没有受伤，向行调报告并请示，进行广播安抚，处置完毕后报告。使用礼貌用语，语气平稳，先安抚，不承诺时间。'
    call('PUT', f'/api/exam-records/{rid}/answers', {'questionId': q['questionId'], 'answer': ans}, tok=s)
sb = call('POST', f'/api/exam-records/{rid}/submit', tok=s)['data']
check('E2E-M7-04', '交卷后客观题自动判分（满分 70）', sb['objectiveScore'] == 70 and sb['status'] == 'REVIEWING', f"{sb}")
sb2 = call('POST', f'/api/exam-records/{rid}/submit', tok=s)['data']
check('E2E-M7-05', '重复交卷只判一次', sb2.get('duplicate') is True, f"{sb2}")
check('E2E-M7-06', '交卷后不能再改答案', call('PUT', f'/api/exam-records/{rid}/answers', {'questionId': 1, 'answer': 'B'}, tok=s)['code'] == 31003, '31003')
tv = call('GET', f'/api/exam-records/{rid}', tok=t)['data']
shorts = [q for q in tv['questions'] if q['qType'] == 'SHORT']
check('E2E-M7-07', '简答题给出初评建议分（无 Key 时为规则估分）', all(q['aiScore'] is not None and q['gradeStatus'] == 'PENDING_MANUAL' for q in shorts), f"{[(q['aiScore'], q['scoreSource']) for q in shorts]}")
check('E2E-M7-08', '未复核完不能发布成绩', call('POST', '/api/exams/2/publish-scores', tok=t)['code'] == 31004, '31004')
for q in shorts: last = call('PUT', f"/api/answer-details/{q['detailId']}/review", {'score': 12}, tok=t)['data']
check('E2E-M7-09', '复核完成后答卷变为已评分', last['recordStatus'] == 'GRADED', f"{last}")
pub = call('POST', '/api/exams/2/publish-scores', tok=t)['data']
my = [e for e in call('GET', '/api/exams', tok=s)['data'] if e['id'] == 2][0]
check('E2E-M7-10', '发布后学员看到总分 94', pub['published'] == 1 and my['score'] == 94, f"score={my['score']}")
r4 = call('POST', '/api/exams/2/start', tok=s4)['data']['recordId']
res = [call('POST', f'/api/exam-records/{r4}/switch', tok=s4)['data'] for _ in range(4)]
check('E2E-M7-11', '切屏超过 3 次强制交卷', res[2]['forced'] is False and res[3]['forced'] is True, f"{[x['switchCount'] for x in res]}")
check('E2E-M7-12', '不在考生名单不能开考', call('POST', '/api/exams/2/start', tok=login('stu02'))['code'] == 31002, '31002')
print(f'\n{P} passed, {F} failed'); sys.exit(1 if F else 0)

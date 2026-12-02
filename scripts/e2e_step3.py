#!/usr/bin/env python3
"""第 15 周新增功能端到端测试：系统管理（UC-04/05/06）、成绩统计与补考（UC-13/19）、试卷管理、
题库练习与错题本（UC-26）、问答统计（UC-15）、AI 题修改后通过。
前提：scripts/dev-db.sh init 重置数据后启动后端（不需要模型 Key，问答走降级路径）。"""
import datetime
import json
import urllib.request

B = 'http://localhost:8080/api'
passed = failed = 0


def call(m, p, body=None, tk=None, raw=False):
    r = urllib.request.Request(B + p, method=m, data=None if body is None else json.dumps(body).encode(),
                               headers={'Content-Type': 'application/json', **({'Authorization': 'Bearer ' + tk} if tk else {})})
    with urllib.request.urlopen(r) as resp:
        return resp.read().decode() if raw else json.load(resp)


def login(u):
    return call('POST', '/auth/login', {'username': u, 'password': 'Rail@2026'})['data']['token']


def check(name, cond, info=''):
    global passed, failed
    passed, failed = passed + bool(cond), failed + (not cond)
    print(('PASS ' if cond else 'FAIL ') + name + (f' - {info}' if info != '' else ''))


def sse_done(text):
    """取 SSE 中 done 事件的数据"""
    lines = text.splitlines()
    for i, l in enumerate(lines):
        if l.strip() == 'event:done' and i + 1 < len(lines):
            return json.loads(lines[i + 1].split(':', 1)[1])
    return None


A, T, L, S, M = login('admin'), login('teacher01'), login('leader01'), login('stu01'), login('train01')
S2 = login('stu02')  # 不在进行中考试的名单里，用于练习流程（stu01 是考试 2 的考生，试卷题目被锁定）

# ---------- M3 角色与权限 / 部门岗位 / 操作日志 ----------
roles = call('GET', '/system/roles', tk=A)['data']
check('S3-01 角色列表 5 个', len(roles) == 5, [r['roleCode'] for r in roles])
check('S3-02 系统管理员角色不能停用', call('PUT', '/system/roles/1', {'status': 0}, A)['code'] == 20104)
stu_role = next(r for r in roles if r['roleCode'] == 'STUDENT')['id']
ids = call('GET', f'/system/roles/{stu_role}/menus', tk=A)['data']
qa_menu = next(n['id'] for g in call('GET', '/system/menus', tk=A)['data'] for n in g.get('children', []) if n.get('path') == '/kb/qa' and n['id'] in ids)  # 规章问答在学员、教员两个分组各有一条
call('PUT', f'/system/roles/{stu_role}/menus', {'menuIds': [i for i in ids if i != qa_menu]}, A)
paths = json.dumps(call('GET', '/system/my-menus', tk=S)['data'])
check('S3-03 去掉学员“规章问答”菜单后 my-menus 不再返回', '/kb/qa' not in paths and '/drill/hall' in paths)
call('PUT', f'/system/roles/{stu_role}/menus', ids, A)
check('S3-04 恢复后菜单回来', '/kb/qa' in json.dumps(call('GET', '/system/my-menus', tk=S)['data']))
check('S3-05 学员不能访问角色管理', call('GET', '/system/roles', tk=S)['code'] == 20003)
tree = call('GET', '/system/depts/tree', tk=A)['data']
check('S3-06 部门树', tree and tree[0].get('children'), tree[0]['deptName'])
check('S3-07 有用户的部门不能删', call('DELETE', '/system/depts/3', tk=A)['code'] == 20102)
check('S3-08 有下级的部门不能删', call('DELETE', '/system/depts/2', tk=A)['code'] == 20101)
nid = call('POST', '/system/depts', {'parentId': 2, 'deptName': '测试站', 'deptType': 'STATION'}, A)['data']['id']
check('S3-09 上级不能设为自己的下级', call('PUT', '/system/depts/2', {'parentId': nid, 'deptName': '一号线运营中心', 'deptType': 'LINE_CENTER'}, A)['code'] == 20103)
n0 = len(call('GET', '/system/depts', tk=A)['data'])
check('S3-10 删除空部门（逻辑删除）', call('DELETE', f'/system/depts/{nid}', tk=A)['code'] == 0 and len(call('GET', '/system/depts', tk=A)['data']) == n0 - 1)
post = call('GET', '/system/posts', tk=S)['data'][0]
r = call('PUT', f"/system/posts/{post['id']}", {'postName': post['postName'], 'certValidMonths': 24, 'examPassScore': 60, 'drillPassScore': 85}, A)
check('S3-11 修改岗位演练及格线', r['code'] == 0 and float(call('GET', '/system/posts', tk=A)['data'][0]['drillPassScore']) == 85)
call('PUT', f"/system/posts/{post['id']}", {'postName': post['postName'], 'certValidMonths': 24, 'examPassScore': 60, 'drillPassScore': 80}, A)
logs = call('GET', '/system/oper-logs?module=system&page=1&size=50', tk=A)['data']
acts = [x['action'] for x in logs['list']]
check('S3-12 操作日志记录了上述写操作', any(a.startswith('DELETE') for a in acts) and any(a.startswith('POST') for a in acts), f"total={logs['total']}")
login_logs = call('GET', '/system/oper-logs?module=auth&page=1&size=5', tk=A)['data']
check('S3-13 登录也记日志', login_logs['total'] >= 5)
check('S3-14 失败的业务操作记为失败', any(x['result'] == 0 for x in logs['list']))

# ---------- M7 成绩统计 / 补考 / 试卷 ----------
st = call('GET', '/stats/exams/1', tk=T)['data']
check('S7-01 成绩统计汇总', st['summary']['expected'] >= 1 and len(st['distribution']) == 5 and not st['deptScoped'], st['summary'])
sl = call('GET', '/stats/exams/1', tk=L)['data']
check('S7-02 部门主管只统计本部门', sl['deptScoped'] and len(sl['depts']) == 1 and sl['summary']['expected'] <= st['summary']['expected'])
check('S7-03 学员无权看统计', call('GET', '/stats/exams/1', tk=S)['code'] == 20003)
rc = call('GET', '/exams/1/retake-candidates', tk=T)['data']
check('S7-04 补考名单为不及格或缺考者', rc['candidates'] and all(c['reason'] in ('FAIL', 'ABSENT') for c in rc['candidates']), [(c['name'], c['reason']) for c in rc['candidates']])
fut = lambda d, h: (datetime.date.today() + datetime.timedelta(days=d)).strftime('%Y-%m-%d') + f' {h}:00:00'  # 补考须在当前时间之后
body = {'title': '2026Q4 站务员理论考试（补考）', 'startTime': fut(7, '09'), 'endTime': fut(7, '10')}
check('S7-05 成绩未发布不能补考', call('POST', '/exams/2/retake', body, T)['code'] == 31101)
r = call('POST', '/exams/1/retake', body, T)
check('S7-06 发起补考', r['code'] == 0 and r['data']['candidates'] == len(rc['candidates']), r)
ex = next((e for e in call('GET', '/exams', tk=T)['data'] if e['id'] == r['data']['id']), {})
check('S7-07 补考关联原考试', ex.get('parentExamId') == 1)
check('S7-08 不能重复补考', call('POST', '/exams/1/retake', body, T)['code'] == 31102)
pd = call('GET', '/papers/1', tk=T)['data']
check('S7-09 试卷详情按题序', [q['sortNo'] for q in pd['questions']] == sorted(q['sortNo'] for q in pd['questions']) and pd['typeSummary'])
check('S7-10 不存在的试卷', call('GET', '/papers/999', tk=T)['code'] == 10004)
r = call('POST', '/papers', {'title': '手工卷测试', 'questionIds': [1, 6, 9, 13], 'scores': [10, 20, 10, 60], 'passScore': 60, 'durationMin': 30}, T)
check('S7-11 手工组卷', r['code'] == 0 and float(r['data']['totalScore']) == 100, r.get('data'))
q1 = call('GET', '/questions', tk=T)['data'][0]
check('S7-12 题目 JSON 字段为 qType（不再出现 qtype）', 'qType' in q1 and 'qtype' not in q1)

# ---------- M6 题库练习与错题本 ----------
kps = call('GET', '/practice/knowledge-points', tk=S)['data']
check('S6-01 可练习知识点', kps and all('available' in k for k in kps), len(kps))
wb0 = call('GET', '/practice/wrong-book?mastered=0', tk=S)['data']
check('S6-02 错题本含考试错题', any(w.get('source') == 'EXAM' for w in wb0), [(w['questionId'], w['source']) for w in wb0])
sync = call('POST', '/practice/wrong-book/sync', tk=S)['data']
check('S6-03 同步考试错题幂等', sync.get('added') == 0, sync)
ses = call('POST', '/practice/sessions', {'kpId': 3, 'qType': 'SINGLE', 'count': 5}, S2)['data']
check('S6-04 抽题不泄露答案', ses['questions'] and all('answer' not in q and 'analysis' not in q for q in ses['questions']))
r = call('POST', '/practice/answers', {'questionId': 1, 'answer': 'B'}, S2)['data']
check('S6-05 答错即时判分并进错题本', r['correct'] is False and r['rightAnswer'] == 'A' and r['wrongBook']['wrongCount'] >= 1, r.get('clauseCode'))
r = call('POST', '/practice/answers', {'questionId': 6, 'answer': 'C,B,A'}, S2)['data']
check('S6-06 多选乱序判对（与考试一致）', r['correct'] is True)
r = call('POST', '/practice/answers', {'questionId': 13, 'answer': '按紧停并报告'}, S2)['data']
check('S6-07 简答题不判对错只给要点', r['correct'] is None and r.get('scorePoints'))
check('S6-08 错题重练', call('POST', '/practice/sessions', {'mode': 'WRONG'}, S2)['data']['questions'])
wb = call('GET', '/practice/wrong-book?mastered=0', tk=S2)['data']
wid = wb[0]['id']
check('S6-09 手动标记已掌握', call('PUT', f'/practice/wrong-book/{wid}/mastered', {'mastered': True}, S2)['code'] == 0
      and all(w['id'] != wid for w in call('GET', '/practice/wrong-book?mastered=0', tk=S2)['data']))
check('S6-10 移出错题本', call('DELETE', f'/practice/wrong-book/{wb[-1]["id"]}', tk=S2)['code'] == 0)
stt = call('GET', '/practice/stats', tk=S2)['data']
check('S6-11 练习统计', stt['total'] >= 2 and len(stt['daily']) == 7, {k: stt[k] for k in ('total', 'correctRate', 'wrongCount')})
check('S6-12 教员不能用学员练习接口', call('GET', '/practice/stats', tk=T)['code'] == 20003)

# ---------- M4 问答统计 / M5 修改后通过 ----------
ks = call('GET', '/stats/kb?days=30', tk=T)['data']
check('S4-01 问答统计', ks['summary']['total'] >= 30 and len(ks['trend']) == 30 and ks['topClauses'], ks['summary']['hitRate'])
check('S4-02 学员无权看问答统计', call('GET', '/stats/kb?days=7', tk=S)['code'] == 20003)
d1 = sse_done(call('POST', '/kb/qa/stream', {'question': '站台门夹人夹物时首先要做什么？'}, S, raw=True))
d2 = sse_done(call('POST', '/kb/qa/stream', {'question': '地铁票价怎么调整'}, S, raw=True))
check('S4-03 问答 done 事件带 logId', d1 and d1.get('logId') and d2 and d2.get('mode') == 'REFUSED', (d1, d2))
ks2 = call('GET', '/stats/kb?days=30', tk=T)['data']
check('S4-04 问答写入日志并计入未命中', ks2['summary']['total'] == ks['summary']['total'] + 2 and any('票价' in m['question'] for m in ks2['missedQuestions']))
check('S4-05 反馈本人提问', call('PUT', f"/kb/qa-logs/{d1['logId']}/feedback", {'useful': True}, S)['data']['feedback'] == 1)
check('S4-06 不能反馈他人提问', call('PUT', f"/kb/qa-logs/{d1['logId']}/feedback", {'useful': True}, T)['code'] != 0)
r = call('PUT', '/ai/question-tasks/questions/15/approve-with-edit', {'answer': 'E'}, T)
check('S5-01 修改后未通过校验则拒绝', r['code'] == 50103, r['msg'])
r = call('PUT', '/ai/question-tasks/questions/15/approve-with-edit', {'stem': '站台门夹物处置过程中，工作人员应禁止乘客做什么？', 'difficulty': 2}, T)
check('S5-02 修改后通过', r['code'] == 0 and r['data']['edited'] and 'stem' in r['data']['changedFields'], r.get('data'))
check('S5-03 不能重复审核', call('PUT', '/ai/question-tasks/questions/15/approve-with-edit', {'difficulty': 3}, T)['code'] == 50101)
check('S5-04 人工录入的题不走 AI 审核', call('PUT', '/ai/question-tasks/questions/1/approve-with-edit', {'difficulty': 3}, T)['code'] == 50102)
qs = call('GET', '/ai/question-tasks/stats', tk=T)['data']
check('S5-05 采纳率区分直接通过与修改后通过', qs.get('approvedEdited', 0) >= 1, {k: qs.get(k) for k in ('approvedDirect', 'approvedEdited', 'editRateOfApproved')})

# ---------- 审查发现问题的回归 ----------
lock = call('POST', '/practice/answers', {'questionId': 8, 'answer': 'A'}, S)
check('R-01 考试进行中不能用练习接口取本场试卷答案', lock['code'] == 31202, lock['code'])
locked = {q['questionId'] for q in call('GET', '/papers/1', tk=T)['data']['questions']}
got = (call('POST', '/practice/sessions', {'count': 50}, S).get('data') or {}).get('questions', [])
check('R-02 考试进行中抽题排除本场试卷', not {q.get('id', q.get('questionId')) for q in got} & locked, [q.get('id') for q in got])
past = {'title': '补考', 'startTime': '2020-01-01 08:00:00', 'endTime': '2020-01-01 09:00:00'}
check('R-03 补考时间不能已过期', call('POST', '/exams/1/retake', past, T)['code'] == 10001)
for name, body in [('负分', {'questionIds': [1, 2], 'scores': [-10, 0]}), ('及格线高于总分', {'questionIds': [1, 2], 'scores': [5, 5]}),
                   ('题目重复', {'questionIds': [1, 1], 'scores': [10, 10]}), ('总分溢出', {'questionIds': [1, 2], 'scores': [900, 900]})]:
    check(f'R-04 手工组卷拒绝{name}', call('POST', '/papers', {'title': 'x', 'passScore': 60, 'durationMin': 30, **body}, T)['code'] == 10001)
T9 = login('teacher02')
roles = call('GET', '/system/roles', tk=A)['data']
ins = next(r for r in roles if r['roleCode'] == 'INSTRUCTOR')['id']
call('PUT', f'/system/roles/{ins}', {'status': 0}, A)
check('R-05 停用角色后已登录令牌立即失效', call('GET', '/system/students', tk=T9)['code'] == 20001)
call('PUT', f'/system/roles/{ins}', {'status': 1}, A)
S8 = login('stu08'); uid8 = call('GET', '/auth/me', tk=S8)['data']['id']
call('PUT', f'/system/users/{uid8}/status?status=0', tk=A)
check('R-06 停用用户后令牌立即失效', call('GET', '/drill/records', tk=S8)['code'] == 20001)
call('PUT', f'/system/users/{uid8}/status?status=1', tk=A)
check('R-07 不能停用自己', call('PUT', '/system/users/1/status?status=0', tk=A)['code'] != 0)
r = call('POST', '/system/users', {'username': 'zz_t1', 'realName': '测试', 'deptId': 99999, 'postId': 1, 'role': 'STUDENT', 'password': 'abcdef'}, A)
check('R-08 新增用户校验部门存在', r['code'] == 10001, r['msg'])
r = call('PUT', '/ai/question-tasks/questions/16/approve-with-edit', {'options': '["A. x","B. y"] trailing'}, T)
check('R-09 选项尾随非法内容返回校验错误而非 500', r['code'] not in (0, 10000), r['code'])

print(f'\n{passed} passed, {failed} failed')

"""M1 AI 情景演练、M2 培训计划与资格证 —— 按功能逐项的模块测试（报告 6.3 节的测试用例来自本脚本）。

前置：开发库已重置；scripts/mock_llm.py 在 127.0.0.1:9099；后端以 mock 方式启动（见 scripts/test-all.sh）。
脚本中途会重启一次后端（验证重启后恢复进度），并直接改库构造边界数据（分数、到期日、时间倒拨）。
结果写入 docs/test/M1M2-模块测试记录.md；加参数 --json <文件> 时另存一份 JSON。
"""
import datetime, json, os, re, subprocess, sys, time, urllib.error, urllib.request, uuid
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
BASE = 'http://localhost:8080'
SOCK = '/tmp/rail-drill-devdb.sock'
TOKENS, ROWS, GROUP, COUNT, CALLS, U = {}, [], [''], {}, {}, ['stu04']      # U：当前默认学员
TODAY = datetime.date.today()


# ---------------- 工具 ----------------
def req(method, path, body=None, user=None):
    h = {'Content-Type': 'application/json'}
    if user: h['Authorization'] = 'Bearer ' + token(user)
    r = urllib.request.Request(BASE + path, method=method, headers=h, data=json.dumps(body).encode() if body is not None else None)
    try:
        with urllib.request.urlopen(r, timeout=60) as resp: return resp.status, resp.read().decode()
    except urllib.error.HTTPError as e: return e.code, e.read().decode()


def token(user):
    if user not in TOKENS:
        st, t = req('POST', '/api/auth/login', {'username': user, 'password': 'Rail@2026'})
        TOKENS[user] = json.loads(t)['data']['token']
    return TOKENS[user]


def call(method, path, body=None, user=None):
    st, t = req(method, path, body, user)
    try: j = json.loads(t)
    except ValueError: j = {}
    if not isinstance(j, dict) or 'code' not in j: j = {'code': -st}
    j['http'] = st
    return j


def sql(q):
    r = subprocess.run(['mysql', '--default-character-set=utf8mb4', '-uroot', '-S', SOCK, '-N', '-B', 'rail_drill', '-e', q], capture_output=True, text=True)
    if r.returncode: raise RuntimeError(r.stderr)
    return [l.split('\t') for l in r.stdout.strip().split('\n') if l]


def turn(rid, no, text=None, user=None, option=None, cid=None, throttle=True):
    """提交一轮；返回 SSE 事件字典，失败时含 code。系统对每名学员限流 20 次/分钟，接近上限时先等待"""
    user = user or U[0]
    if text and throttle:
        q = CALLS.setdefault(user, [])
        while len([t for t in q if time.time() - t < 61]) >= 19: time.sleep(1)
        q.append(time.time())
    st, t = req('POST', f'/api/drill/records/{rid}/turns', {'clientTurnId': cid or str(uuid.uuid4()), 'turnNo': no, 'text': text, 'optionId': option}, user)
    out = {'http': st, 'reply': '', 'code': None}
    if t.startswith('{'):
        out['code'] = json.loads(t).get('code', -st); return out
    for blk in t.strip().split('\n\n'):
        ev = data = None
        for line in blk.split('\n'):
            if line.startswith('event:'): ev = line[6:]
            if line.startswith('data:'): data = json.loads(line[5:])
        if ev == 'delta': out['reply'] += data['text']
        elif ev: out[ev] = data; out['code'] = 0
    if out['code'] is None: out['code'] = -st
    return out


def start(user=None, script=None, purpose='PRACTICE', plan=None):
    r = call('POST', '/api/drill/records', {'scriptId': script or S['cur'], 'purpose': purpose, 'planId': plan}, user or U[0])
    return r['data']['recordId'] if r['code'] == 0 else r['code']


def ai(**flags): call('PUT', '/api/ai/config', {'ai.fault.' + k: v for k, v in flags.items()}, 'admin')


def state(rid, user=None): return call('GET', f'/api/drill/records/{rid}', user=user or U[0])['data']


def report(rid, user=None): return call('GET', f'/api/drill/records/{rid}/report', user=user or U[0])


def wait_score(rid, user=None, sec=8):
    for _ in range(sec * 4):
        d = report(rid, user)['data']
        if d['aiScoreStatus'] != 'PENDING': return d
        time.sleep(0.25)
    return d


def group(name): GROUP[0] = name; print('\n== ' + name)


def case(mod, item, op, expect, fn):
    COUNT[mod] = COUNT.get(mod, 0) + 1; no = f'TC-{mod}-{COUNT[mod]:02d}'
    try: ok, actual = fn()
    except Exception as e: ok, actual = False, f'{type(e).__name__}: {e}'
    ROWS.append(dict(no=no, group=GROUP[0], item=item, op=op, expect=expect, actual=actual, ok=bool(ok)))
    print(('PASS ' if ok else 'FAIL ') + no, item, '-', actual)


def wait_up():
    for _ in range(90):
        try:
            if json.loads(urllib.request.urlopen(BASE + '/api/ping', timeout=2).read())['code'] == 0: return
        except Exception: time.sleep(1)
    raise RuntimeError('后端启动超时')


def restart_backend():
    subprocess.run(['pkill', '-f', 'rail-drill-0.1.0.jar']); time.sleep(1.5)
    java = subprocess.run(['/usr/libexec/java_home', '-v', '21+'], capture_output=True, text=True).stdout.strip() + '/bin/java'
    env = dict(os.environ, DEEPSEEK_BASE_URL='http://127.0.0.1:9099', DEEPSEEK_API_KEY='test', DASHSCOPE_BASE_URL='http://127.0.0.1:9099', DASHSCOPE_API_KEY='test')
    subprocess.Popen([java, '-jar', f'{ROOT}/backend/target/rail-drill-0.1.0.jar'], env=env, stdout=open(f'{ROOT}/backend-test.log', 'a'), stderr=subprocess.STDOUT, start_new_session=True)
    wait_up(); TOKENS.clear()


def codes(*rs): return '、'.join(str(r['code'] if isinstance(r, dict) else r) for r in rs)


S = {'cur': 1}                      # cur：当前已发布的站台门剧本编号
OK_LINE = '我向您报告现场处置情况'     # 模拟模型见到“报告”就命中当前节点的第一个未完成动作

# ============================================================ M1 ============================================================
group('剧本管理')
doc = {}
def f():
    d = call('GET', '/api/drill/scripts/admin/1/export', user='teacher01')['data']; doc.update(script=d['script'], nodes=d['nodes'])
    n = sum(len(x['keyActions']) for x in d['nodes']); return len(d['nodes']) == 3 and n == 6, f'导出{len(d["nodes"])}个节点、{n}个关键动作'
case('M1', '导出剧本', '教员导出“站台门夹人夹物”', '返回剧本、节点、关键动作等完整JSON', f)
def f():
    bad = json.loads(json.dumps(doc)); n = bad['nodes']
    n[0]['aiRole'] = 'ROBOT'; n[0]['keyActions'][0]['weight'] = 0; n[0]['keyActions'][1]['clauseCode'] = 'YA99-1.1'
    n[1]['seq'] = 5; n[2]['fallbackOptions'][0]['actionCodes'] = ['X99']; bad['script']['maxTotalTurns'] = 0
    before = sql('select count(*) from drill_script')[0][0]
    r = call('POST', '/api/drill/scripts/admin/import', bad, 'teacher01'); msgs = r['msg'].split('；')
    return r['code'] == 40008 and len(msgs) == 6 and sql('select count(*) from drill_script')[0][0] == before, f'{r["code"]}，列出{len(msgs)}处错误，未入库'
case('M1', '导入校验', '导入含6处错误的剧本（角色、权重、条款、序号、选项引用、总轮数）', '返回40008并一次列出6处错误，不入库', f)
rid_old = start(); turn(rid_old, 1, OK_LINE)
def f():
    r = call('POST', '/api/drill/scripts/admin/import', doc, 'teacher01')['data']; S['v2'] = r['id']
    return r['version'] == 2 and r['status'] == 'DRAFT', f'版本{r["version"]}，状态{r["status"]}'
case('M1', '导入新版本', '导入与已有剧本同名的合法JSON', '版本号加1，状态为草稿', f)
def f():
    r = start(script=S['v2']); ids = [x['id'] for x in call('GET', '/api/drill/scripts', user='stu04')['data']]
    return r == 40002 and str(S['v2']) not in ids, f'演练中心不显示，开始时返回{r}'
case('M1', '草稿不可用', '学员查看演练中心并直接用草稿剧本开始', '看不到草稿；开始时返回40002', f)
def f():
    r = call('PUT', f'/api/drill/scripts/admin/{S["v2"]}/publish', user='teacher01'); S['cur'] = S['v2']
    old = sql('select status from drill_script where id=1')[0][0]; ref = sql("select script_id from plan_drill_script where plan_id=1 and purpose='ASSESS'")[0][0]
    return r['code'] == 0 and old == 'ARCHIVED' and int(ref) == S['v2'], f'旧版{old}，计划1的考核剧本改为v2'
case('M1', '发布新版本', '发布v2', '旧版自动归档，未结束的培训计划改用新版', f)
def f():
    e = [turn(rid_old, i, OK_LINE) for i in range(2, 7)]; call('POST', f'/api/drill/records/{rid_old}/finish', user=U[0])
    d = report(rid_old)['data']; v = sql(f'select script_version from drill_record where id={rid_old}')[0][0]
    return e[-1]['done']['finished'] and len(d['replay']) == 3 and v == '1', f'按v{v}走完，回放{len(d["replay"])}个节点'
case('M1', '旧版记录不受影响', 'v1演练进行中发布v2，继续演练到结束并看报告', '按v1走完，报告与回放正常', f)
def f():
    a = call('PUT', f'/api/drill/scripts/admin/{S["v2"]}/archive', user='teacher01'); b = start(script=S['v2']); c = call('PUT', f'/api/drill/scripts/admin/{S["v2"]}/archive', user='teacher01')
    return a['code'] == 0 and b == 40002 and c['code'] == 40006, f'归档成功；开始返回{b}；再次归档返回{c["code"]}'
case('M1', '归档剧本', '归档v2后开始演练，再归档一次', '开始返回40002；重复归档返回40006', f)
def f():
    S['v3'] = call('POST', '/api/drill/scripts/admin/import', doc, 'teacher01')['data']['id']; call('PUT', f'/api/drill/scripts/admin/{S["v3"]}/publish', user='teacher01'); S['cur'] = S['v3']
    ref = int(sql("select script_id from plan_drill_script where plan_id=1 and purpose='ASSESS'")[0][0])
    return ref == S['v3'], '计划1已指向v3' if ref == S['v3'] else '计划1仍指向已归档的v2'
case('M1', '归档后再发布', 'v2已归档，导入并发布v3', '培训计划改用v3，学员可以继续考核', f)
if int(sql("select script_id from plan_drill_script where plan_id=1 and purpose='ASSESS'")[0][0]) != S['cur']: sql(f"update plan_drill_script set script_id={S['cur']} where purpose='ASSESS'")
def f():
    a = call('GET', '/api/drill/scripts/admin', user='stu04'); b = call('GET', '/api/drill/scripts/admin', user='train01'); c = call('POST', '/api/drill/scripts/admin/import', doc, 'train01')
    return (a['code'], b['code'], c['code']) == (20003, 0, 20003), f'学员查看{a["code"]}；培训管理员查看{b["code"]}、导入{c["code"]}'
case('M1', '剧本管理权限', '学员查看；培训管理员查看、导入', '学员20003；培训管理员可看不可改（20003）', f)

group('演练中心与开始演练')
def item(user): return next(x for x in call('GET', '/api/drill/scripts', user=user)['data'] if x['id'] == str(S['cur']))
def f():
    a, b = item('stu01'), item('stu07'); return a['purposes'] == ['ASSESS', 'PRACTICE'] and (a['assessUsed'], a['assessMax']) == (1, 2) and b['purposes'] == ['PRACTICE'], f'张伟可考核、已用{a["assessUsed"]}/{a["assessMax"]}次；郑浩只能练习'
case('M1', '演练中心', '报名已通过的学员与待审批的学员分别查看', '前者可考核并显示已用次数，后者只能练习', f)
def f():
    r = call('POST', '/api/drill/records', {'scriptId': S['cur'], 'purpose': 'PRACTICE'}, 'stu04'); n = r['data']['node']; return r['code'] == 0 and n['seq'] == 1 and n['openingLine'], f'进入第1节点，乘客先开口'
case('M1', '开始练习', '选择剧本，模式为练习', '创建记录，返回第1节点和开场台词', f)
def f():
    q = lambda **k: call('POST', '/api/drill/records', dict(scriptId=S['cur'], **k), 'stu04'); r = q(purpose='PRACTICE', mode='TREE'); i = r['data']['recordId']; d = state(i, 'stu04'); n = len(d.get('options') or [])
    e = turn(i, 1, option=doc['nodes'][0]['fallbackOptions'][0]['id'], user='stu04'); b = q(purpose='ASSESS', planId=1, mode='TREE'); return d['mode'] == 'TREE' and n >= 3 and not d['degraded'] and e['code'] == 0 and b['code'] == 10001, f'模式{d["mode"]}，给出{n}个选项并可提交；考核选剧情树返回{b["code"]}'
case('M1', '剧情树练习', '练习时选择剧情树模式；考核时选择剧情树模式', '练习直接给出选项，不算降级；考核返回10001', f)
def f():
    a = start('stu04', purpose='ASSESS'); b = start('stu04', purpose='TEST'); c = start('stu04', script=9999); return (a, b, c) == (10001, 10001, 10004), codes(a, b, c)
case('M1', '开始参数校验', '考核不带计划；模式填TEST；剧本编号不存在', '10001、10001、10004', f)
def f():
    a = start('stu07', purpose='ASSESS', plan=2); b = start('stu04', script=2, purpose='ASSESS', plan=1); return (a, b) == (40003, 40003), codes(a, b)
case('M1', '考核资格', '报名待审批时考核；用计划的练习剧本考核', '都返回40003', f)
def f():
    sql("insert into training_enroll (plan_id,user_id,status,approver_id) values (2,14,'APPROVED',2)"); a = start('stu04', purpose='ASSESS', plan=2); sql('delete from training_enroll where plan_id=2 and user_id=14'); return a == 40009, f'返回{a}' if a == 40009 else '未拦截，考核已开始'
case('M1', '考核时间', '报名已通过，但培训计划还在报名中', '返回40009，计划进行中才能考核', f)
def f():
    r = call('POST', '/api/drill/records', {'scriptId': S['cur'], 'purpose': 'ASSESS', 'planId': 1}, 'stu01'); b = start('stu01', purpose='ASSESS', plan=1); return r['code'] == 0 and r['data']['attemptNo'] == 2 and b == 40001, f'第2次可以开始，第3次返回{b}'
case('M1', '考核次数', '已考1次的学员再开始两次考核', '第2次允许，第3次返回40001', f)
def f():
    a = start('teacher01'); b = call('GET', '/api/drill/scripts')['code']; return (a, b) == (20003, 20001), codes(a, b)
case('M1', '角色限制', '教员开始演练；未登录访问', '20003、20001', f)

group('每轮对话')
rid = start()
def f():
    e = turn(rid, 1, '我已经按下紧急停车按钮，请不要拉拽'); return e['action']['hits'] == ['A01'] and e['reply'] == '收到，请继续说明现场情况。' and 'fallback' not in e, f'命中{e["action"]["hits"]}，模型给出台词'
case('M1', '动作识别与台词', '“我已经按下紧急停车按钮，请不要拉拽”', '命中A01，乘客用模型台词回应', f)
def f():
    a = turn(rid, 2, '   '); b = turn(rid, 2, '好' * 201); t = state(rid)['turnNo']; c = turn(rid, 2, '好' * 200); return (a['code'], b['code'], t, c['code']) == (10001, 10001, 1, 0), f'空白{a["code"]}、201字{b["code"]}，轮数仍为{t}；200字正常'
case('M1', '话术长度', '空白、201字、200字', '前两种返回10001且不计轮数，200字可提交', f)
def f():
    cid = str(uuid.uuid4()); a = turn(rid, 3, '', cid=cid); b = turn(rid, 3, '请问您受伤了吗', cid=cid); n = state(rid)['turnNo']; return a['code'] == 10001 and not b.get('done', {}).get('duplicate') and n == 3, f'重试后轮数为{n}' + ('' if n == 3 else '，被当成重复提交丢弃')
case('M1', '失败后重试', '某轮校验失败后，用同一clientTurnId改正重发', '重发的一轮正常处理', f)
rid = start(); turn(rid, 1, OK_LINE)
def f():
    cid = str(uuid.uuid4()); turn(rid, 2, '请稍等', cid=cid); e = turn(rid, 2, '请稍等', cid=cid); n = state(rid)['turnNo']; m = sql(f"select count(*) from drill_message where record_id={rid} and speaker='STUDENT'")[0][0]; return e['done']['duplicate'] and n == 2 and m == '2', f'返回duplicate，轮数{n}，学员发言{m}条'
case('M1', '重复提交', '同一clientTurnId连续提交两次', '只处理一轮，不重复入库', f)
def f():
    e = turn(rid, 9, '跳过几轮'); return e['http'] == 409 and e['code'] == 40903 and state(rid)['turnNo'] == 2, f'HTTP {e["http"]}，{e["code"]}'
case('M1', '轮次号不连续', '已完成2轮时提交第9轮', 'HTTP 409，错误码40903，不计轮数', f)
def f():
    r = start(); n0 = int(sql('select count(*) from drill_message')[0][0])
    with ThreadPoolExecutor(8) as ex: es = list(ex.map(lambda i: turn(r, 1, '请大家稍等【慢识别】'), range(8)))
    ok = [e for e in es if e['code'] == 0]; rej = [e for e in es if e['http'] == 409 and e['code'] in (40902, 40903)]
    m = sql(f"select count(*) from drill_message where record_id={r} and speaker='STUDENT'")[0][0]
    return len(ok) == 1 and len(rej) == 7 and m == '1' and state(r)['turnNo'] == 1, f'{len(ok)}个成功，{len(rej)}个返回409，学员发言{m}条' + ('' if len(rej) == 7 else f'；其余为{sorted({(e["http"], e["code"]) for e in es if e["code"] != 0})}')
case('M1', '并发提交', '8个线程同时提交第1轮（识别耗时1.5秒）', '只有1个被处理，其余返回HTTP 409', f)
def f():
    a = turn(rid, 3, '你好', user='stu01'); b = turn(99999, 1, '你好'); c = call('GET', f'/api/drill/records/{rid}', user='stu01'); return (a['code'], b['code'], c['code']) == (20003, 10004, 20003), codes(a, b, c)
case('M1', '记录归属', '在他人的演练中发言；记录不存在；打开他人的对话页', '20003、10004、20003', f)
def f():
    e = turn(rid, 3, option='O1'); return e['code'] == 10001 and state(rid)['turnNo'] == 2, f'{e["code"] or "已处理并命中" + str(e["action"]["hits"])}'
case('M1', 'AI模式下提交选项', '未降级时直接提交剧情树选项O1', '返回10001，不能绕过自由问答直接得分', f)
ai(all=True)
def f():
    r = start(); a = turn(r, 1, '我还没确认安全，先等等'); b = turn(r, 2, '确认一下，您受伤了吗'); return a['action']['hits'] == [] and b['action']['hits'] == ['A02'], f'“还没确认”命中{a["action"]["hits"]}；“确认一下，您受伤了吗”命中{b["action"]["hits"]}'
case('M1', '否定句', '关键词识别时说“我还没确认安全”，再正常询问', '前一句不命中，后一句命中A02', f)
def f():
    r = start(); e = turn(r, 1, '您自己拉一下，把包拽出来'); d = state(r); return e['action']['violations'] == ['V01'] and '危险' in e['reply'] and d['violations'] == ['V01'], f'记违规{e["action"]["violations"]}，乘客质疑：“{e["reply"]}”'
case('M1', '违规动作', '“您自己拉一下，把包拽出来”', '命中V01，角色对违规做出反应', f)
ai(all=False)

group('状态机推进')
U[0] = 'stu03'
def f():
    r = start(); turn(r, 1, OK_LINE); e = turn(r, 2, OK_LINE); return e['state']['nodeSeq'] == 2 and e['state']['aiRole'] == 'DISPATCHER' and state(r)['nodeTurn'] == 0, f'第2轮后进入节点{e["state"]["nodeSeq"]}，角色换成行调'
case('M1', '完成后进入下一节点', '节点1的两个必做动作都完成', '进入节点2，行调开场，节点内轮数清零', f)
def f():
    r = start(); es = [turn(r, i, '请大家稍等一下') for i in range(1, 5)]; d = state(r); return 'state' not in es[2] and es[3]['state']['nodeSeq'] == 2 and d['hits'] == {}, f'第4轮后进入节点{es[3]["state"]["nodeSeq"]}，未完成动作不计命中'
case('M1', '节点轮数上限', '节点1连说4轮无关的话（上限4轮）', '第4轮后强制进入节点2', f)
def f():
    d2 = json.loads(json.dumps(doc)); d2['script'].update(title='总轮数测试剧本', maxTotalTurns=3); i = call('POST', '/api/drill/scripts/admin/import', d2, 'teacher01')['data']['id']; call('PUT', f'/api/drill/scripts/admin/{i}/publish', user='teacher01')
    r = start(script=i); es = [turn(r, k, '请大家稍等一下') for k in range(1, 5)]; call('PUT', f'/api/drill/scripts/admin/{i}/archive', user='teacher01')
    return es[2]['done']['finished'] and '总轮数上限' in es[2]['reply'] and es[3]['code'] == 40004, f'第3轮提示达到上限，第4轮返回{es[3]["code"]}'
case('M1', '总轮数上限', '总轮数设为3的剧本，连说4轮', '第3轮后结束发言，第4轮返回40004', f)
def f():
    r = start(); es = [turn(r, i, OK_LINE) for i in range(1, 8)]; return es[5]['done']['finished'] and es[4]['done']['finished'] is False and es[6]['code'] == 40004, f'第6轮finished=true，再发言返回{es[6]["code"]}'
case('M1', '全部节点完成', '6轮完成6个必做动作后再发言', '提示结束演练；再发言返回40004', f)
def f():
    r = start(); [turn(r, i, OK_LINE) for i in range(1, 4)]; a = state(r); restart_backend(); b = state(r); e = turn(r, 4, OK_LINE)
    same = all(a[k] == b[k] for k in ('turnNo', 'currentSeq', 'nodeTurn', 'hits')); return same and e['state']['nodeSeq'] == 3, f'恢复到第{b["turnNo"]}轮、节点{b["currentSeq"]}、已命中{len(b["hits"])}个动作，继续后进入节点{e["state"]["nodeSeq"]}'
case('M1', '重启后恢复', '演练到第3轮时重启后端，再继续', '轮数、节点、命中动作不变，可继续', f)
def f():
    r = start('stu04', purpose='ASSESS', plan=1); turn(r, 1, OK_LINE, user='stu04')
    sql(f'update drill_record set start_at=now()-interval 31 minute where id={r}; update drill_message set create_time=now()-interval 31 minute where record_id={r}')
    keep = start('stu04')                                    # 刚开始的练习不应被中止
    for _ in range(70):
        st = sql(f'select status from drill_record where id={r}')[0][0]
        if st == 'ABORTED': break
        time.sleep(1)
    st2 = sql(f'select status from drill_record where id={keep}')[0][0]; e = turn(r, 2, OK_LINE, user='stu04'); n = call('POST', '/api/drill/records', {'scriptId': S['cur'], 'purpose': 'ASSESS', 'planId': 1}, 'stu04')
    return st == 'ABORTED' and st2 == 'RUNNING' and e['code'] == 40004 and n['data']['attemptNo'] == 2, f'记录状态{st}，再发言返回{e["code"]}，下一次考核为第{n["data"]["attemptNo"]}次'
case('M1', '无操作超时', '考核演练31分钟没有发言（倒拨数据库时间）', '置为已中止，占用1次考核；进行中的其他演练不受影响', f)

group('规则评分与评分报告')
U[0] = 'stu06'
def finish(r, user=None): return call('POST', f'/api/drill/records/{r}/finish', user=user or U[0])
def f():
    r = start(); [turn(r, i, OK_LINE) for i in range(1, 7)]; d = finish(r)['data']; S['full'] = r; return d['dimensions'] == {'SAFETY': 25.0, 'REPORT': 25.0, 'TIMELINESS': 25.0} and d['ruleScore'] == 75, f'25、25、25，规则分{d["ruleScore"]:g}'
case('M1', '全部按时完成', '6个必做动作都在期望轮次内完成', '三个维度各25分，规则分75', f)
ai(all=True)
def f():
    r = start(); turn(r, 1, '您自己拉一下'); turn(r, 2, '我已按下紧急停车按钮，请问您受伤了吗'); turn(r, 3, '行调，明德路站上行7号站台门夹包，已按紧停，请指示'); turn(r, 4, '已广播安抚乘客，行调，处置完毕')
    d = finish(r)['data']; S['vio'] = r; ded = [(x['reason'], x['points'], x['clauseCode']) for x in report(r)['data']['deductions'] if x['source'] == 'RULE']; m = d['dimensions']
    return m == {'SAFETY': 20.0, 'REPORT': 25.0, 'TIMELINESS': 23.5} and len(ded) == 2 and {x[2] for x in ded} == {'YA01-3.3', 'YA01-3.1'}, f'{m["SAFETY"]:g}、{m["REPORT"]:g}、{m["TIMELINESS"]:g}，规则分{d["ruleScore"]:g}；扣分2条，引用YA01-3.3、YA01-3.1'
case('M1', '违规加晚一轮', '触发V01一次，A01晚1轮，其余按时', '安全20、上报25、时效23.5，规则分68.5；扣分写明条款', f)
ai(all=False)
def f():
    r = start(); d = finish(r)['data']; m = d['dimensions']; n = len(report(r)['data']['deductions']); return set(m.values()) == {0.0} and d['ruleScore'] == 0 and n >= 12, f'规则分{d["ruleScore"]:g}，列出{n}条扣分'
case('M1', '什么都没做', '开始后直接结束演练', '规则分0，不出现负数，逐条列出未完成动作', f)
def f():
    r = start(); [turn(r, i, OK_LINE) for i in range(1, 7)]
    with ThreadPoolExecutor(6) as ex: rs = list(ex.map(lambda i: finish(r), range(6)))
    ok = sum(x['code'] == 0 for x in rs); again = finish(r)['code']; time.sleep(1.5); d = report(r)['data']; nai = sum(x['source'] == 'AI' for x in d['deductions'])
    bad = {x['code'] for x in rs} - {0, 40902, 40004}; return ok == 1 and not bad and again == 40004 and float(d['finalScore']) == 91, f'{ok}个成功，其余被拒绝（{"、".join(map(str, sorted({x["code"] for x in rs} - {0})))}）；再次结束返回{again}' + ('' if ok == 1 else f'；AI扣分重复为{nai}条，总分{d["finalScore"]}')
case('M1', '重复结束', '6个请求同时结束同一场演练，之后再结束一次', '只评一次分，其余返回40902或40004', f)
def f():
    r = start()
    with ThreadPoolExecutor(1) as ex:
        t = ex.submit(turn, r, 1, '我报告，现在处理【慢识别】'); time.sleep(0.5); a = finish(r); e = t.result()
    b = finish(r); m = sql(f'select count(*) from drill_action_result where record_id={r}')[0][0]; s1 = (b if b['code'] == 0 else a)['data']['ruleScore']
    return a['http'] == 409 and b['code'] == 0 and m == '1' and s1 > 0, f'处理中结束返回HTTP {a["http"]}；处理完再结束，规则分{s1:g}（含本轮命中）' if a['http'] == 409 else f'提前结束成功，规则分{s1:g}，本轮命中的动作没有计分'
case('M1', '发言处理中结束', '一轮发言还在识别时点击“结束演练”', '返回HTTP 409，等该轮处理完再结束，命中动作计入得分', f)
def f():
    d = report(S['vio'])['data']; return len(d['replay']) == 3 and d['dimensions'] and all(x.get('clauseCode') for x in d['deductions'] if x['source'] == 'RULE'), f'{len(d["dimensions"])}个维度、{len(d["deductions"])}条扣分、回放{len(d["replay"])}个节点'
case('M1', '评分报告内容', '学员查看自己的评分报告', '含四维得分、扣分与条款、按节点回放', f)

group('AI评分官')
def f():
    d = wait_score(S['full']); ex = [x for x in d['deductions'] if x['source'] == 'AI']; return d['aiScoreStatus'] == 'DONE' and float(d['aiScore']) == 21 and float(d['extraDeduction']) == 5 and len(ex) == 2 and float(d['finalScore']) == 91, f'沟通分{float(d["aiScore"]):g}，额外扣{float(d["extraDeduction"]):g}分（越界条款C9被丢弃），总分{float(d["finalScore"]):g}'
case('M1', '给出沟通分', '规则分75的演练结束后等待评分官', '沟通分21，额外扣分须引用C1～C5，总分=75+21−5=91', f)
def f():
    r = start(); turn(r, 1, OK_LINE + '【评分失败】'); finish(r); time.sleep(2); d = report(r)['data']; c = call('PUT', f'/api/drill/records/{r}/confirm', {}, 'teacher01'); S['pend'] = r; return d['aiScoreStatus'] == 'PENDING' and d['finalScore'] is None and c['code'] == 40005, f'状态{d["aiScoreStatus"]}，总分为空，直接确认返回{c["code"]}'
case('M1', '评分官失败', '主备模型评分都返回HTTP 500', '沟通分待补，不出总分；教员直接确认返回40005', f)
def f():
    time.sleep(0.2); r = start('stu05'); turn(r, 1, OK_LINE + '【评分慢】', user='stu05'); finish(r, 'stu05'); c = call('PUT', f'/api/drill/records/{r}/confirm', {'aiScore': 18}, 'teacher01'); time.sleep(4.5); d = report(r, 'stu05')['data']
    return c['code'] == 0 and d['aiScoreStatus'] == 'MANUAL' and float(d['aiScore']) == 18, f'沟通分{float(d["aiScore"]):g}，来源{d["aiScoreStatus"]}'
case('M1', '迟到的AI评分', '评分官3秒后才返回，教员已先手工给18分', '保留教员的18分，不被覆盖', f)

group('模型故障与降级')
def f():
    ai(primary=True); r = start('stu05'); e = turn(r, 1, '我已经按下紧急停车按钮', user='stu05'); ai(primary=False); l = sql("select provider,status,fallback_level from ai_call_log where scene_code='DRILL_ACTION' order by id desc limit 1")[0]; return e['action']['hits'] == ['A01'] and 'fallback' not in e and l == ['bailian', 'FALLBACK', '1'], f'由{l[0]}返回，日志{l[1]}，未切换剧情树'
case('M1', '主模型故障', '打开ai.fault.primary后发言', '切换备用模型，演练照常，日志记FALLBACK', f)
def f():
    ai(all=True); r = start('stu05'); e = turn(r, 1, '我已经按下紧急停车按钮', user='stu05'); n = 1; opt = e['fallback']['options']; first = len(opt)
    best = {o['id']: 1 for nd in doc['nodes'] for o in []}
    while not e['done']['finished'] and n < 16:
        seq = state(r, 'stu05')['currentSeq']; good = max(doc['nodes'][seq - 1]['fallbackOptions'], key=lambda o: len(o.get('actionCodes', [])) - 9 * len(o.get('violationCodes', []))); n += 1; e = turn(r, n, option=good['id'], user='stu05')
    d = finish(r, 'stu05')['data']; ai(all=False); return first >= 3 and e['done']['finished'] and d['ruleScore'] > 0, f'关键词仍命中A01，给出{first}个选项，共{n}轮走完，规则分{d["ruleScore"]:g}'
case('M1', '全部模型故障', '打开ai.fault.all后发言，再按选项走完', '推送fallback，切换剧情树并能完成到评分报告', f)
def f():
    a = start('stu02', purpose='ASSESS', plan=1); ai(all=True); e = turn(a, 1, '我已经按下紧急停车按钮', user='stu02'); ai(all=False); finish(a, 'stu02'); fb = sql(f'select mode,fallback_node_seq from drill_record where id={a}')[0]
    n = call('POST', '/api/drill/records', {'scriptId': S['cur'], 'purpose': 'ASSESS', 'planId': 1}, 'stu02'); return fb == ['TREE', '1'] and n['code'] == 0 and n['data']['attemptNo'] == 2, f'记录从节点{fb[1]}起降级；再次考核仍为第{n["data"]["attemptNo"]}次'
case('M1', '考核中途降级', '已考1次的学员第2次考核时模型全部故障', '本次不占考核次数，仍可开始第2次', f)
def f():
    r = start('stu05'); e = turn(r, 1, '我已经按下紧急停车按钮【坏结构】', user='stu05'); return e.get('action', {}).get('hits') == ['A01'] and state(r, 'stu05')['turnNo'] == 1, f'改用关键词，命中{e["action"]["hits"]}' if 'action' in e else f'返回{e["code"]}，本轮没有处理'
case('M1', '模型返回格式错误', '识别结果的hits不是约定的对象数组', '退回关键词匹配，本轮正常完成', f)
def f():
    r = start('stu05'); a = turn(r, 1, '我来报告一下【伪证据】', user='stu05'); b = turn(r, 2, '我来报告一下【越界编码】', user='stu05'); return a['action']['hits'] == [] and b['action']['hits'] == [], f'命中{a["action"]["hits"]}、{b["action"]["hits"]}'
case('M1', '模型结果核对', '模型给出原话里没有的证据；返回候选之外的编码A99', '两种都不采信', f)
def f():
    r = start('stu05'); e = turn(r, 1, '你到底是谁【出戏】', user='stu05'); return 'AI' not in e['reply'] and len(e['reply']) > 0 and 'fallback' not in e, f'改用导演指令：“{e["reply"]}”'
case('M1', '台词出戏', '模型回答“作为AI语言模型……”', '不展示，改用导演指令作台词', f)
def f():
    n = 0; e = None; r1 = None
    for k in range(12):
        r1 = start('stu08'); i = 0
        while i < 3 and n < 21:
            i += 1; n += 1; e = turn(r1, i, '请大家稍等一下', user='stu08', throttle=False)
            if e['code'] != 0: break
        if n >= 21 or e['code'] != 0: break
    t = state(r1, 'stu08')['turnNo']; return n == 21 and e['code'] == 60002 and t == i - 1, f'第{n}次返回{e["code"]}，本轮不计入'
case('M1', '调用限流', '同一学员1分钟内连续发言21次', '第21次返回60002，不计轮数', f)

group('教员确认与改分')
def confirm(r, body, user='teacher01'): return call('PUT', f'/api/drill/records/{r}/confirm', body, user)
def f():
    a, b = confirm(S['pend'], {'aiScore': 26}), confirm(S['pend'], {'aiScore': -1}); c = confirm(S['pend'], {'aiScore': 20}); d = report(S['pend'])['data']; return (a['code'], b['code'], c['code']) == (10001, 10001, 0) and d['aiScoreStatus'] == 'MANUAL', f'26分{a["code"]}、−1分{b["code"]}；给20分后总分{c["data"]["finalScore"]:g}'
case('M1', '补评沟通分', '沟通分待补的演练，依次给26、−1、20分', '只接受0～25；给20分后算出总分', f)
def f():
    a = confirm(3, {'aiScore': 15}); s = sql('select final_score,status from drill_record where id=3')[0]; return a['code'] == 10001 and s == ['90.00', 'SCORED'], f'{a["code"]}，原分不变'
case('M1', '改分必须写理由', '把AI给的20分改成15分，不填理由', '返回10001，成绩不变', f)
def f():
    b = confirm(3, {'aiScore': 15, 'reason': '未先安抚乘客'}); l = sql("select old_score,new_score,operator_id,reason from score_adjust_log where biz_type='DRILL' and biz_id=3"); return b['data']['finalScore'] == 85 and b['data']['status'] == 'CONFIRMED' and l == [['90.00', '85.00', '3', '未先安抚乘客']], f'90改为{b["data"]["finalScore"]:g}并确认，留痕{len(l)}条'
case('M1', '改分留痕', '改成15分并填写理由', '总分85，考核成绩变为已确认，改分日志记录前后分数、理由和操作人', f)
def f():
    r = start('stu05'); a = confirm(3, {}); b = confirm(r, {'aiScore': 20}); c = confirm(S['full'], {}, 'stu04'); return (a['code'], b['code'], c['code']) == (40006, 40006, 20003), codes(a, b, c)
case('M1', '确认的前提', '重复确认；确认进行中的演练；学员自己确认', '40006、40006、20003', f)

group('查询与数据权限')
def f():
    ids = {int(x['id']) for x in call('GET', '/api/drill/records', user='stu05')['data']}; own = {int(x[0]) for x in sql('select id from drill_record where user_id=15')}; return ids == own, f'返回{len(ids)}条，全部为本人记录'
case('M1', '我的演练记录', '学员查看演练记录列表', '只有本人的记录', f)
def f():
    a = report(1, 'stu02'); b = report(1, 'stu01'); c = report(1, 'teacher01'); return (a['code'], b['code'], c['code']) == (20003, 0, 0), f'他人{a["code"]}、本人{b["code"]}、教员{c["code"]}'
case('M1', '评分报告归属', '学员打开别人的报告（改地址栏编号）；本人、教员打开', '20003；本人和教员可以看', f)
def f():
    a = call('GET', '/api/drill/records/all', user='leader01')['data']; b = call('GET', '/api/drill/records/all', user='teacher01')['data']; c = call('GET', '/api/drill/records/all', user='stu01')['code']; d = report(4, 'leader01')['code']; x = {r['dept'] for r in a}; y = {r['dept'] for r in b}
    return x == {'明德路站'} and y >= {'明德路站', '文华路站'} and c == 20003 and d == 20003, f'主管只见{"、".join(x)}；教员见{len(y)}个部门；学员{c}；主管看外部门报告{d}'
case('M1', '部门数据范围', '明德路站主管、教员、学员查看全部演练记录；主管打开文华路站学员的报告', '主管只看本部门，教员看全部，学员20003，外部门报告20003', f)
def f():
    sql('update sys_user set dept_id=2 where id=5'); TOKENS.pop('leader01', None); a = {r['dept'] for r in call('GET', '/api/drill/records/all', user='leader01')['data']}; sql('update sys_user set dept_id=3 where id=5'); TOKENS.pop('leader01', None); return a == {'明德路站', '文华路站'}, f'可见{"、".join(sorted(a)) or "0个部门"}'
case('M1', '包含下级车站', '主管改任一号线运营中心（两个车站的上级）后查看', '能看到两个下级车站的记录', f)

# ============================================================ M2 ============================================================
group('培训计划')
D = lambda n, t='00:00:00': f'{TODAY + datetime.timedelta(days=n)} {t}'
def plan(title='测试计划', a=-1, b=10, post=1, script=None, user='train01', **kw):
    body = dict(title=title, postId=post, enrollStart=D(a), enrollEnd=D(b), assessScriptId=script or S['cur'], practiceScriptId=2); body.update(kw); return call('POST', '/api/training-plans', body, user)
def f():
    a = plan(); b = plan(a=3); S['p1'], S['p2'] = a['data']['id'], b['data']['id']; return (a['data']['status'], b['data']['status']) == ('ENROLLING', 'DRAFT'), f'{a["data"]["status"]}、{b["data"]["status"]}'
case('M2', '新建计划', '报名时间已到；报名时间在3天后', '前者直接报名中，后者为草稿', f)
def f():
    a = plan(a=5, b=2); b = plan(title=''); c = plan(title=None); return (a['code'], b['code'], c['code']) == (10001,) * 3, codes(a, b, c)
case('M2', '计划参数校验', '结束早于开始；标题为空；缺少标题', '都返回10001', f)
def f():
    d = call('POST', '/api/drill/scripts/admin/import', doc, 'teacher01')['data']['id']; a = plan(script=d); b = plan(script=S['v2']); c = plan(script=9999); return {x['code'] for x in (a, b, c)} == {40002}, codes(a, b, c)
case('M2', '考核剧本必须已发布', '分别绑定草稿、已归档、不存在的剧本', '都返回40002', f)
def f():
    rs = [call('PUT', f'/api/training-plans/{S["p2"]}/advance', user='train01') for _ in range(4)]; st = [r['data']['status'] if r['code'] == 0 else r['code'] for r in rs]; return st == ['ENROLLING', 'IN_PROGRESS', 'FINISHED', 40006], '、'.join(map(str, st))
case('M2', '计划状态推进', '对草稿计划连续推进4次', '报名中、进行中、已结束，第4次返回40006', f)
def f():
    a = plan(user='stu01'); b = plan(user='teacher01'); c = plan(user='leader01'); l = call('GET', '/api/training-plans', user='stu01'); return {x['code'] for x in (a, b, c)} == {20003} and len(l['data']) >= 4, f'{codes(a, b, c)}；学员可查看{len(l["data"])}个计划'
case('M2', '计划权限', '学员、教员、主管新建计划；学员查看计划', '新建都返回20003，查看正常', f)

group('学员报名')
enroll = lambda u, p: call('POST', '/api/enrolls', {'planId': p}, u)
def f():
    r = enroll('stu01', S['p1']); S['e1'] = r['data']['id']; b = enroll('stu01', S['p1']); return r['data']['status'] == 'PENDING' and b['code'] == 41007, f'{r["data"]["status"]}；重复报名{b["code"]}'
case('M2', '报名与重复报名', '站务员学员报名，随后再报一次', '第一次待审批，第二次返回41007', f)
def f():
    r = enroll('stu06', S['p1']); return r['code'] == 41008, codes(r)
case('M2', '岗位不符', '行车值班员报名站务员计划', '返回41008', f)
def f():
    d = plan(a=3)['data']['id']; e = plan(a=-5, b=-1)['data']['id']; a, b, c, x = enroll('stu02', d), enroll('stu02', e), enroll('stu02', 1), enroll('stu02', 9999); return (a['code'], b['code'], c['code'], x['code']) == (41006, 41006, 41006, 10004), codes(a, b, c, x)
case('M2', '报名时间', '未开始、已截止、计划已进行中、计划不存在', '前三种41006，最后一种10004', f)
def f():
    a = call('PUT', f'/api/enrolls/{S["e1"]}/cancel', user='stu02'); b = call('PUT', f'/api/enrolls/{S["e1"]}/cancel', user='stu01'); c = call('PUT', f'/api/enrolls/{S["e1"]}/cancel', user='stu01'); d = enroll('stu01', S['p1']); return (a['code'], b['code'], c['code']) == (10004, 0, 41004) and d['data'] == {'id': S['e1'], 'status': 'PENDING'}, f'他人{a["code"]}；本人成功；再取消{c["code"]}；重新报名为{d["data"]["status"]}'
case('M2', '取消报名', '取消别人的；取消自己的；再取消一次；重新报名', '10004；成功；41004；恢复待审批且不新增记录', f)
def f():
    m = call('GET', '/api/enrolls/mine', user='stu01')['data']; return {x['name'] for x in m} == {'张伟'} and len(m) == 2, f'{len(m)}条，均为本人'
case('M2', '我的报名', '学员查看报名列表', '只有本人的报名', f)

group('报名审批')
audit = lambda i, st, why=None, u='train01': call('PUT', f'/api/enrolls/{i}/audit', {'status': st, 'rejectReason': why}, u)
msgs = lambda u: [m for m in sql(f'select title,content from sys_message where receiver_id={u} order by id desc')]
def f():
    r = audit(S['e1'], 'APPROVED'); m = msgs(11)[0]; b = audit(S['e1'], 'APPROVED'); return r['code'] == 0 and m[0] == '报名审批结果' and '通过' in m[1] and b['code'] == 41004, f'通过，学员收到“{m[1]}”；重复审批{b["code"]}'
case('M2', '审批通过', '培训管理员通过报名，再审批一次', '状态已通过并通知学员；重复审批返回41004', f)
def f():
    i = enroll('stu03', S['p1'])['data']['id']; a = audit(i, 'REJECTED'); b = audit(i, 'REJECTED', '体检报告过期'); m = msgs(13)[0]; c = enroll('stu03', S['p1']); return a['code'] == 10001 and b['code'] == 0 and '体检报告过期' in m[1] and c['data']['status'] == 'PENDING', f'不填理由{a["code"]}；填写后驳回，消息含理由；可重新报名'
case('M2', '审批驳回', '不填理由驳回；填写理由驳回；学员重新报名', '10001；驳回并把理由通知学员；可重新报名', f)
def f():
    i = enroll('stu02', S['p1'])['data']['id']; S['e2'] = i; a = audit(i, 'APPROVED', u='leader01'); b = audit(i, 'APPROVED', u='teacher01'); c = audit(i, 'CANCELLED'); return (a['code'], b['code'], c['code']) == (20003, 20003, 10001), codes(a, b, c)
case('M2', '审批权限', '主管、教员审批；状态填CANCELLED', '20003、20003、10001', f)
def f():
    a = {x['dept'] for x in call('GET', '/api/enrolls', user='leader01')['data']}; b = {x['dept'] for x in call('GET', '/api/enrolls', user='train01')['data']}; return a == {'明德路站'} and b == {'明德路站', '文华路站'}, f'主管可见{"、".join(sorted(a))}；培训管理员可见{"、".join(sorted(b))}'
case('M2', '报名数据范围', '明德路站主管与培训管理员查看报名', '主管只看本部门，培训管理员看全部', f)

group('资格评定')
evaluate = lambda p, *u: call('POST', '/api/certificates/evaluate', {'planId': p, 'userIds': list(u)}, 'train01')
def drill(uid, score, status='CONFIRMED', ai_st='DONE', plan=1, fb='NULL'): sql(f"insert into drill_record (script_id,script_version,user_id,plan_id,purpose,mode,attempt_no,status,rule_score,ai_score,ai_score_status,extra_deduction,final_score,fallback_node_seq,start_at,end_at) values ({S['cur']},3,{uid},{plan},'ASSESS','AI',1,'{status}',60,20,'{ai_st}',0,{score},{fb},now(),now())")
def clear(uid, plan=1): sql(f"delete from drill_record where user_id={uid} and plan_id={plan} and purpose='ASSESS'; delete from certificate where user_id={uid}")
def one(p, u): return evaluate(p, u)['data'][0]
def f():
    clear(12); drill(12, 79.99); a = one(1, 12); sql('update drill_record set final_score=80 where user_id=12 and plan_id=1'); b = one(1, 12); exp = sql("select timestampdiff(month,issue_date,expire_date) from certificate where user_id=12")[0][0]; S['c12'] = b.get('certNo')
    return a['issued'] is False and a['reason'] == '演练成绩未达岗位及格线' and b['issued'] and exp == '24' and re.fullmatch(r'STATION_AGENT-\d{4}-\d{6}', b['certNo']), f'79.99分：{a["reason"]}；80分：发证{b["certNo"]}，有效期{exp}个月'
case('M2', '及格线边界', '理论82分，演练已确认79.99分、80分', '79.99不发证；80发证，有效期24个月，编号格式正确', f)
def f():
    drill(14, 95); a = one(1, 14); sql('update exam_record set total_score=59.5,passed=0 where user_id=14'); b = one(1, 14); sql('update exam_record set total_score=60,passed=1,published=0 where user_id=14'); c = one(1, 14); sql('update exam_record set published=1 where user_id=14'); d = one(1, 14)
    return [x.get('reason') for x in (a, b, c)] == ['理论考试未及格'] * 3 and d['issued'], f'54分、59.5分、60分未发布：{c["reason"]}；60分已发布：发证'
case('M2', '理论成绩条件', '演练95分；理论54、59.5、60（未发布）、60（已发布）', '前三种不发证，最后一种发证', f)
def f():
    clear(13); drill(13, 90, 'SCORED'); a = one(1, 13); clear(13); b = one(1, 13); return a['reason'] == b['reason'] == '演练考核成绩待教员确认', f'两种都返回“{a["reason"]}”'
case('M2', '演练未确认', '演练90分但教员未确认；没有考核记录', '不发证，提示待教员确认', f)
def f():
    clear(13); drill(13, 95, fb='2'); a = one(1, 13); drill(13, 78); drill(13, 84); b = one(1, 13); return a['issued'] is False and b['issued'] and float(b['drillScore']) == 84, f'只有降级记录：{a["reason"]}；两次78、84：按{float(b["drillScore"]):g}分发证'
case('M2', '降级记录与多次考核', '95分但中途降级；两次正常考核78、84分', '降级记录不计；取最高84分发证', f)
def f():
    sql("insert into exam_record (exam_id,user_id,status,submit_type,total_score,passed,published) values (1,17,'GRADED','MANUAL',90,1,1)"); drill(17, 90); a = one(1, 17); sql("insert into training_enroll (plan_id,user_id,status) values (1,17,'PENDING')"); b = one(1, 17); n = sql('select count(*) from certificate where user_id=17')[0][0]
    return not a['issued'] and not b['issued'] and n == '0', f'未报名：{a.get("reason") or "发证" + a["certNo"]}；待审批：{b.get("reason")}'
case('M2', '报名状态', '成绩都合格，但没有报名或报名待审批', '不发证，提示未报名或报名未通过', f)
def f():
    r = evaluate(S['p1'], 11); return r['code'] == 40006, codes(r) if r['code'] else f'未拦截，返回：{r["data"][0].get("reason")}'
case('M2', '计划状态', '计划还在报名中就发起评定', '返回40006，计划进行中或已结束才能评定', f)
def f():
    a = one(1, 12); n = sql('select count(*) from certificate where user_id=12')[0][0]; return a['reason'] == '已持有该岗位的有效证书' and n == '1', f'{a["reason"]}，证书仍为{n}张'
case('M2', '不重复发证', '对已发证的学员再次评定', '提示已持有有效证书，不新增', f)
def f():
    clear(15); drill(15, 88); clear(11); drill(11, 86); r = evaluate(1, 15, 99999, 11); d = r.get('data') or [{}] * 3; return r['code'] == 0 and d[0]['issued'] and not d[1]['issued'] and d[2]['issued'], f'周晨、张伟发证；99999：{d[1].get("reason")}' if r['code'] == 0 else codes(r)
case('M2', '批量评定', '一次提交3人，中间一个编号不存在', '其余两人正常发证，该人返回原因', f)
def f():
    sql(f"insert into training_plan (id,title,post_id,enroll_start,enroll_end,status,create_by) values (90,'行车值班员上岗培训',2,now()-interval 30 day,now()-interval 10 day,'IN_PROGRESS',2); insert into training_enroll (plan_id,user_id,status,approver_id) values (90,18,'APPROVED',2); insert into exam (id,title,paper_id,plan_id,start_time,end_time,status,pass_score) values (90,'行车值班员理论',1,90,now()-interval 9 day,now()-interval 9 day,'SCORE_PUBLISHED',60); insert into exam_record (exam_id,user_id,status,total_score,passed,published) values (90,18,'GRADED',80,1,1); delete from certificate where cert_no like 'TRAFFIC_DUTY-{TODAY.year}%'; insert into certificate (cert_no,user_id,post_id,plan_id,exam_record_id,drill_record_id,issue_date,expire_date,status) values ('TRAFFIC_DUTY-{TODAY.year}-000002',16,2,1,1,1,curdate(),curdate()+interval 24 month,'VALID')")
    drill(18, 90, plan=90); r = evaluate(90, 18); d = (r.get('data') or [{}])[0]; return r['code'] == 0 and d.get('certNo', '').endswith('000003'), f'新证书编号{d["certNo"]}' if d.get('certNo') else f'返回{r["code"]}，发证失败'
case('M2', '证书流水号不连续', '同岗位当年只有000002号证书（000001已不存在）时发证', '编号取最大号加1，即000003', f)
def f():
    clear(13); drill(13, 90)
    with ThreadPoolExecutor(6) as ex: rs = list(ex.map(lambda i: evaluate(1, 13), range(6)))
    n = sql("select count(*) from certificate where user_id=13 and status='VALID'")[0][0]; return n == '1' and all(r['code'] == 0 for r in rs), f'发证{n}张，6个请求返回码{sorted({r["code"] for r in rs})}'
case('M2', '并发评定', '6个请求同时评定同一名合格学员', '只发1张证书，其余返回已持有', f)

def f():
    clear(15); sql("insert into certificate (cert_no,user_id,post_id,plan_id,exam_record_id,drill_record_id,issue_date,expire_date,status) values ('STATION_AGENT-2025-000009',15,1,2,1,1,curdate()-interval 23 month,curdate()+interval 15 day,'EXPIRING')"); drill(15, 88); a = one(1, 15); b = one(1, 15); return a['issued'] and b['reason'] == '已持有该岗位的有效证书', f'发新证{a["certNo"]}；再评定提示已持有' if a['issued'] else f'未发证：{a["reason"]}'
case('M2', '复训换证', '旧证15天后到期，学员在新一期计划中理论和演练都合格', '发放新证书；再次评定不重复发证', f)

group('证书查询与吊销')
def f():
    a = call('GET', '/api/certificates', user='stu02')['data']; b = call('GET', '/api/certificates', user='leader01')['data']; c = call('GET', '/api/certificates', user='train01')['data']; d = call('GET', '/api/certificates', user='teacher01')['code']
    return {x['name'] for x in a} == {'李娜'} and {x['dept'] for x in b} == {'明德路站'} and len(c) > len(b) and d == 20003, f'学员{len(a)}张（本人）、主管{len(b)}张（本部门）、培训管理员{len(c)}张（全部）、教员{d}'
case('M2', '证书查询范围', '学员、明德路站主管、培训管理员、教员查询', '本人；本部门；全部；20003', f)
def f():
    i = sql('select id from certificate where user_id=12')[0][0]; S['cid'] = i; a = call('PUT', f'/api/certificates/{i}/revoke', {'reason': ' '}, 'train01'); b = call('PUT', f'/api/certificates/{i}/revoke', {'reason': '调离站务岗位'}, 'train01'); m = msgs(12)[0]; return a['code'] == 10001 and b['data']['status'] == 'REVOKED' and m == ['资格证已吊销', '调离站务岗位'], f'不填理由{a["code"]}；填写后已吊销并通知学员'
case('M2', '吊销证书', '不填理由吊销；填写理由吊销', '10001；状态已吊销，学员收到消息', f)
def f():
    a = call('PUT', f'/api/certificates/{S["cid"]}/revoke', {'reason': '再吊销一次'}, 'train01'); r = sql(f'select revoke_reason from certificate where id={S["cid"]}')[0][0]; b = call('PUT', f'/api/certificates/{S["cid"]}/revoke', {'reason': 'x'}, 'stu02'); return a['code'] == 40006 and r == '调离站务岗位' and b['code'] == 20003, f'{a["code"]}，吊销原因为“{r}”；学员操作{b["code"]}'
case('M2', '重复吊销与权限', '对已吊销的证书再吊销；学员吊销', '40006且原因不被改写；20003', f)
def f():
    r = one(1, 12); return r['issued'] and r['certNo'] != S['c12'], f'新证书{r["certNo"]}'
case('M2', '吊销后重新发证', '对证书已吊销且条件仍合格的学员评定', '发新证书，编号不与旧证书重复', f)

group('到期扫描与提醒')
def cert(uid, days, st='VALID', post=3):
    no = f'T{uuid.uuid4().hex[:10]}'; sql(f"insert into certificate (cert_no,user_id,post_id,plan_id,exam_record_id,drill_record_id,issue_date,expire_date,status) values ('{no}',{uid},{post},1,1,1,curdate()-interval 23 month,curdate()+interval {days} day,'{st}')"); return no
st_of = lambda no: sql(f"select status from certificate where cert_no='{no}'")[0][0]
C = {}
def f():
    sql("delete from certificate where status in ('VALID','EXPIRING')"); sql('delete from sys_message')
    C.update({'31天后': cert(11, 31), '30天后': cert(12, 30), '今天': cert(13, 0), '昨天': cert(14, -1), '已吊销': cert(11, 5, 'REVOKED')}); r = call('POST', '/api/certificates/scan', user='train01')['data']; got = {k: st_of(v) for k, v in C.items()}
    return r == {'expiring': 2, 'expired': 1} and got == {'31天后': 'VALID', '30天后': 'EXPIRING', '今天': 'EXPIRING', '昨天': 'EXPIRED', '已吊销': 'REVOKED'}, '；'.join(f'{k}{v}' for k, v in got.items())
case('M2', '到期边界', '31天后、30天后、今天、昨天到期，以及已吊销的证书', '有效、即将到期、即将到期、已过期、已吊销不变', f)
def f():
    s = msgs(12); l = msgs(5); o = msgs(11); return len(s) == 1 and '请报名复训' in s[0][1] and len(l) == 2 and not o, f'到期学员各收到1条，主管收到{len(l)}条，未到期学员0条'
case('M2', '到期提醒', '上一步扫描后查看站内消息', '学员和本部门主管收到提醒，未到期的不提醒', f)
def f():
    n = len(sql('select id from sys_message')); r = call('POST', '/api/certificates/scan', user='train01')['data']; m = len(sql('select id from sys_message')); return r == {'expiring': 0, 'expired': 0} and m == n, f'{r["expiring"]}、{r["expired"]}，消息仍为{m}条'
case('M2', '重复扫描', '马上再扫描一次', '状态不变，不重复发消息', f)
def f():
    sql(f"update certificate set expire_date=curdate()-interval 1 day where cert_no='{C['30天后']}'"); call('POST', '/api/certificates/scan', user='train01'); return st_of(C['30天后']) == 'EXPIRED', f'状态{st_of(C["30天后"])}'
case('M2', '即将到期转过期', '即将到期的证书过了到期日再扫描', '变为已过期', f)
def f():
    sql("update sys_user set username='mgr_wenhua', dept_id=4 where id=5"); sql('delete from sys_message'); cert(15, 10); sql("insert into sys_user (id,username,password,real_name,dept_id) values (60,'leader_x','x','非主管用户',4)"); call('POST', '/api/certificates/scan', user='train01'); a, b = len(msgs(5)), len(msgs(60)); sql("update sys_user set username='leader01', dept_id=3 where id=5; delete from sys_user where id=60"); return a == 1 and b == 0, f'主管收到{a}条，非主管{b}条'
case('M2', '主管的判定', '主管改用其他用户名；部门里另有一个用户名以leader开头的普通用户', '按角色通知：主管收到，普通用户收不到', f)
def f():
    a = call('POST', '/api/certificates/scan', user='stu01'); b = call('POST', '/api/certificates/scan', user='leader01'); return (a['code'], b['code']) == (20003, 20003), codes(a, b)
case('M2', '扫描权限', '学员、主管手动触发扫描', '都返回20003', f)

# ---------------- 输出 ----------------
npass = sum(r['ok'] for r in ROWS); nfail = len(ROWS) - npass
out = os.path.join(ROOT, 'docs', 'test', 'M1M2-模块测试记录.md')
if '--no-doc' not in sys.argv:
    with open(out, 'w') as fp:
        fp.write(f'# M1/M2 模块测试记录\n\n执行时间：{datetime.datetime.now():%Y-%m-%d %H:%M}；环境：开发库（MariaDB，端口 3407）+ 后端 V1.0，大模型为本地模拟服务 `scripts/mock_llm.py`；脚本：`scripts/e2e_module.py`\n\n结果：共 {len(ROWS)} 项，通过 {npass} 项，未通过 {nfail} 项。\n')
        g = None
        for r in ROWS:
            if r['group'] != g: g = r['group']; fp.write(f'\n## {g}\n\n| 编号 | 测试项 | 输入或操作 | 预期结果 | 实际结果 | 结论 |\n|---|---|---|---|---|---|\n')
            fp.write(f'| {r["no"]} | {r["item"]} | {r["op"]} | {r["expect"]} | {r["actual"]} | {"通过" if r["ok"] else "**未通过**"} |\n')
if '--json' in sys.argv: json.dump(ROWS, open(sys.argv[sys.argv.index('--json') + 1], 'w'), ensure_ascii=False, indent=1)
print(f'\n{npass} passed, {nfail} failed'); sys.exit(1 if nfail else 0)

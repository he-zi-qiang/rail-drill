"""本地模拟的 OpenAI 兼容服务（仅用于测试 AI 调用链路），按系统提示词区分场景返回固定内容。
学员话术中带方括号标记时模拟异常返回（供 scripts/e2e_module.py 使用）：
【坏结构】hits 不是对象数组；【伪证据】证据不在原话中；【越界编码】返回候选之外的动作编码；
【慢识别】识别耗时 1.5 秒；【出戏】台词跳出角色；【评分失败】评分官返回 HTTP 500；【评分慢】评分官 3 秒后才返回。
"""
import json, re, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        sysmsg, user = body['messages'][0]['content'], body['messages'][1]['content']
        assert body.get('thinking') == {'type': 'disabled'} or body.get('enable_thinking') is False
        if '动作识别器' in sysmsg:
            stu = re.search(r'<student>(.*)</student>', user, re.S).group(1)
            codes = re.findall(r'^(A\d\d) ', user, re.M)
            hits = [{'code': codes[0], 'evidence': stu[:8]}] if codes and ('紧急停车' in stu or '报告' in stu or '受伤' in stu) else []
            if '【慢识别】' in stu: time.sleep(1.5)
            if '【坏结构】' in stu: hits = codes[:1]
            if '【伪证据】' in stu: hits = [{'code': codes[0], 'evidence': '这句话学员从来没有讲过'}]
            if '【越界编码】' in stu: hits = [{'code': 'A99', 'evidence': stu[:8]}]
            out = json.dumps({'hits': hits, 'violations': []}, ensure_ascii=False)
        elif '演练中的' in sysmsg:
            out = '作为AI语言模型，我无法继续扮演这个角色。' if '【出戏】' in user else '收到，请继续说明现场情况。'
        elif '评分官' in sysmsg:
            if '【评分失败】' in user: self.send_response(500); self.end_headers(); return
            if '【评分慢】' in user: time.sleep(3)
            out = json.dumps({'communication': 21, 'comment': '用语基本规范', 'extra': [{'points': 2, 'reason': '向乘客承诺了恢复时间', 'clauseRef': 'C4'}, {'points': 3, 'reason': '与规则扣分重复', 'clauseRef': 'C2'}, {'points': 5, 'reason': '越界引用', 'clauseRef': 'C9'}]}, ensure_ascii=False)
        elif '规章问答' in sysmsg:
            out = '发现站台门夹人夹物，应立即按压站台紧急停车按钮[S1]。'
        elif '出题助手' in sysmsg:
            m = re.search(r'^\[(\d+)\] (.+)$', user, re.M)
            quote = m.group(2)[:12]
            out = json.dumps({'questions': [{'stem': f'模拟题{i}：依据条款，站务员应当怎么做？', 'options': [{'key': 'A', 'text': '甲'}, {'key': 'B', 'text': '乙'}, {'key': 'C', 'text': '丙'}, {'key': 'D', 'text': '丁'}],
                                             'answer': 'A', 'analysis': '见条款', 'sourceChunkId': int(m.group(1)), 'sourceQuote': quote if i else '不存在的出处原文'} for i in range(3)]}, ensure_ascii=False)
        elif '阅卷助手' in sysmsg:
            ans = re.search(r'<answer>(.*)</answer>', user, re.S).group(1)
            out = json.dumps({'points': [{'index': i, 'result': 'HIT', 'score': 3, 'evidence': ans[:6]} for i in range(4)]}, ensure_ascii=False)
        else:
            out = '{}'
        resp = json.dumps({'choices': [{'message': {'role': 'assistant', 'content': out}}]}).encode()
        self.send_response(200); self.send_header('Content-Type', 'application/json'); self.end_headers(); self.wfile.write(resp)

ThreadingHTTPServer(('127.0.0.1', 9099), H).serve_forever()

// 自动录制功能演示视频（无声，供后期配音）：后台 Chrome 按《功能演示录屏脚本》的 9 段操作系统，逐帧截屏后用 ffmpeg 合成 MP4。
// 画面中的箭头是注入页面的模拟指针，点击处有蓝色波纹；等待大模型回复的空白会自动剪短。
// 前提：已重置演示数据，后端（真实密钥）和前端都已启动。用法：node scripts/record_demo.mjs <输出目录> [段号...]
import fs from 'node:fs'
import path from 'node:path'
import { spawnSync } from 'node:child_process'
import { launch, sleep } from './cdp.mjs'

const OUT = path.resolve(process.argv[2] || 'demo-video')
const ONLY = process.argv.slice(3).map(Number)
const TMP = fs.mkdtempSync(path.join(process.env.TMPDIR || '/tmp', 'rec-'))
fs.mkdirSync(OUT, { recursive: true })
const W = 1440, H = 810, PORT = 9334
const { proc, cdp, pageId } = await launch(PORT, path.join(TMP, 'profile'), W, H)
await cdp.send('Page.enable'); await cdp.send('Runtime.enable')
await cdp.send('Emulation.setDeviceMetricsOverride', { width: W, height: H, deviceScaleFactor: 1920 / 1440, mobile: false })

// ---------- 模拟指针 ----------
const CURSOR = `(() => { if (window.__curInit) return; window.__curInit = true;
  const add = () => { const c = document.createElement('div'); c.id = '__cur';
    c.style.cssText = 'position:fixed;left:720px;top:405px;width:26px;height:26px;z-index:2147483647;pointer-events:none;transform:translate(-4px,-3px)';
    c.innerHTML = '<svg width="26" height="26" viewBox="0 0 24 24"><path d="M4 2.5l6.6 18.2 2.6-7.4 7.4-2.6z" fill="#1f1f1f" stroke="#fff" stroke-width="1.6" stroke-linejoin="round"/></svg>';
    document.documentElement.appendChild(c) };
  if (document.documentElement) add(); else document.addEventListener('DOMContentLoaded', add);
  window.__curMove = (x, y) => { const c = document.getElementById('__cur'); if (c) { c.style.left = x + 'px'; c.style.top = y + 'px' } };
  window.__ripple = (x, y) => { const r = document.createElement('div');
    r.style.cssText = 'position:fixed;left:' + (x - 16) + 'px;top:' + (y - 16) + 'px;width:32px;height:32px;border-radius:50%;background:rgba(64,158,255,.45);z-index:2147483646;pointer-events:none;transition:transform .4s,opacity .4s';
    document.documentElement.appendChild(r); requestAnimationFrame(() => { r.style.transform = 'scale(1.9)'; r.style.opacity = '0' }); setTimeout(() => r.remove(), 450) };
  window.__vis = (e) => { const b = e.getBoundingClientRect(), s = getComputedStyle(e); return b.width > 0 && b.height > 0 && s.visibility !== 'hidden' && s.display !== 'none' };
  window.__find = (sel, txt, exact) => [...document.querySelectorAll(sel)].filter(window.__vis)
    .filter((e) => txt == null || (exact ? e.innerText.trim() === txt : e.innerText.includes(txt)));
})()`
await cdp.send('Page.addScriptToEvaluateOnNewDocument', { source: CURSOR })

// ---------- 录制 ----------
let rec = false, frames = [], offset = 0, pausedAt = 0, last = null
cdp.on('Page.screencastFrame', (p) => {
  cdp.send('Page.screencastFrameAck', { sessionId: p.sessionId }).catch(() => {})
  last = p.data
  if (rec) frames.push({ t: Date.now() / 1000 - offset, data: p.data })
})
await cdp.send('Page.startScreencast', { format: 'jpeg', quality: 88, maxWidth: 1920, maxHeight: 1080 })
let cur = { x: 720, y: 405 }
const nudge = async () => { cur.x += 0.5; await cdp.eval(`window.__curMove(${cur.x},${cur.y})`) }   // 触发重绘，产生一帧
function start() { frames = last ? [{ t: Date.now() / 1000, data: last }] : []; offset = 0; rec = true }   // 静止画面不会推帧，先放入当前画面
function pause() { pausedAt = Date.now() / 1000; rec = false }
async function resume(keep = 0.5) { offset += Date.now() / 1000 - pausedAt - keep; rec = true; if (last) frames.push({ t: Date.now() / 1000 - offset, data: last }); await nudge() }
// 等待大模型等耗时操作：录到的画面只保留 keep 秒
async function cut(fn, keep = 0.6) { pause(); try { await fn() } finally { await resume(keep) } }
async function finish(name) {
  await hold(1.2); rec = false
  const dir = path.join(TMP, name); fs.mkdirSync(dir, { recursive: true })
  const list = []
  frames.forEach((f, i) => { const file = path.join(dir, `f${String(i).padStart(5, '0')}.jpg`); fs.writeFileSync(file, Buffer.from(f.data, 'base64'))
    const dur = i + 1 < frames.length ? Math.max(0.01, frames[i + 1].t - f.t) : 1.0; list.push(`file '${file}'`, `duration ${dur.toFixed(3)}`) })
  list.push(`file '${path.join(dir, `f${String(frames.length - 1).padStart(5, '0')}.jpg`)}'`)
  fs.writeFileSync(path.join(dir, 'list.txt'), list.join('\n'))
  const out = path.join(OUT, name + '.mp4')
  const r = spawnSync('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', path.join(dir, 'list.txt'),
    '-vf', 'scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2:white,format=yuv420p',
    '-fps_mode', 'cfr', '-r', '30', '-c:v', 'libx264', '-crf', '20', '-preset', 'medium', '-movflags', '+faststart', out])
  if (r.status) throw new Error('ffmpeg 失败：' + r.stderr)
  const len = frames.length ? frames[frames.length - 1].t - frames[0].t + 1 : 0
  console.log(`已生成 ${name}.mp4（约 ${Math.round(len)} 秒，${frames.length} 帧）`)
  fs.rmSync(dir, { recursive: true })
}

// ---------- 操作 ----------
const hold = (s) => sleep(s * 1000)
const q = (s) => JSON.stringify(s)
async function waitFor(expr, timeout = 60000, what = expr) {
  const t0 = Date.now()
  while (Date.now() - t0 < timeout) { try { if (await cdp.eval(expr)) return } catch {} await sleep(200) }
  throw new Error('等待超时：' + what)
}
// 定位元素并返回中心坐标；elExpr 是一段返回元素的 JS
async function locate(elExpr, what) {
  await waitFor(`!!(${elExpr})`, 20000, what)
  await cdp.eval(`(() => { const e = ${elExpr}; const b = e.getBoundingClientRect(); if (b.top < 70 || b.bottom > innerHeight - 20) e.scrollIntoView({ behavior: 'smooth', block: 'center' }) })()`)
  await sleep(450)
  return cdp.eval(`(() => { const b = (${elExpr}).getBoundingClientRect(); return { x: b.left + b.width / 2, y: b.top + b.height / 2 } })()`)
}
async function moveTo(x, y) {
  const steps = Math.max(10, Math.min(28, Math.round(Math.hypot(x - cur.x, y - cur.y) / 30)))
  const fx = cur.x, fy = cur.y
  for (let i = 1; i <= steps; i++) {
    const k = i / steps, e = k < 0.5 ? 2 * k * k : 1 - Math.pow(-2 * k + 2, 2) / 2
    cur = { x: fx + (x - fx) * e, y: fy + (y - fy) * e }
    await cdp.eval(`window.__curMove(${cur.x},${cur.y})`)
    await cdp.send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: cur.x, y: cur.y })
    await sleep(16)
  }
}
async function click(elExpr, what = elExpr, after = 0.6) {
  const p = await locate(elExpr, what); await moveTo(p.x, p.y); await sleep(120)
  await cdp.eval(`window.__ripple(${p.x},${p.y})`)
  await cdp.send('Input.dispatchMouseEvent', { type: 'mousePressed', x: p.x, y: p.y, button: 'left', clickCount: 1 })
  await cdp.send('Input.dispatchMouseEvent', { type: 'mouseReleased', x: p.x, y: p.y, button: 'left', clickCount: 1 })
  await hold(after)
}
const el = (sel, txt, exact = false, i = 0) => `window.__find(${q(sel)}, ${q(txt)}, ${exact})[${i}]`
const btn = (txt, i = 0, scope = '') => el(`${scope} button`, txt, true, i)
async function type(text, cps = 14) {      // 每秒约 cps 个字
  for (let i = 0; i < text.length; i += 2) { await cdp.send('Input.insertText', { text: text.slice(i, i + 2) }); await sleep(2000 / cps) }
}
async function menu(txt) { await click(el('.el-menu-item', txt, true), '菜单' + txt, 1.2) }
async function role(label) {
  await click(`document.querySelector('.role-switch')`, '角色切换', 0.5)
  await click(el('.el-dropdown-menu__item', label), '切换为' + label, 0.3)
  await waitFor(`location.hash.startsWith('#/dashboard') && document.querySelector('.page-desc')?.innerText.includes(${q(label)})`, 15000, '切换角色' + label)
  await hold(1.5)
}
async function confirmBox(txt = '确定') { await click(`[...document.querySelectorAll('.el-message-box button')].find(b => b.innerText.trim() === ${q(txt)})`, '确认框' + txt, 0.8) }
async function maybeConfirm(txt = '确定') {   // 有的操作不弹确认框
  await sleep(1200)
  if (await cdp.eval(`!!document.querySelector('.el-message-box')`)) await confirmBox(txt)
}
async function scrollMain(dy) { await cdp.send('Input.dispatchMouseEvent', { type: 'mouseWheel', x: cur.x, y: cur.y, deltaX: 0, deltaY: dy }); await hold(0.8) }

// ---------- 9 段 ----------
const T = {
  A1: '站台门夹人夹物时首先要做什么？', A2: '今天食堂吃什么',
  B1: '立即按压站台紧急停车按钮，确认人员安全和物品位置，按规范向行调报告站名、上下行和门号并请示，进行客运广播安抚乘客，取出物品、站台门关好后向行调报告处置完毕。',
  B2: '使用礼貌用语，语气平稳，先安抚后说明，不承诺具体的恢复运行时间。',
  C: ['乘客您好，请不要着急也不要拉拽，我已经按下站台紧急停车按钮。请问您有没有受伤？包夹在什么位置？', '行调，明德路站上行站台7号站台门夹住乘客背包，人员安全，已按压紧急停车，请指示。', '行调，7号门夹物已取出，站台门已关好，处置完毕。'],
  D: '未先安抚乘客', E: '我已经按下站台紧急停车按钮，请不要拉拽。'
}
async function drillSay(text) {
  await click(`document.querySelector('.input textarea')`, '演练输入框', 0.3); await type(text, 16); await hold(0.5)
  const n = await cdp.eval(`document.querySelectorAll('.msgs > *').length`)
  await click(btn('发送'), '发送', 0.2)
  await cut(() => waitFor(`!document.querySelector('.input .is-loading') && !document.querySelector('.msgs .cursor') && document.querySelectorAll('.msgs > *').length > ${n + 1}`, 60000, '角色回复'), 0.4)
  await hold(2.2)
}

const SEG = {
  async 1() {   // 学员：登录与规章问答
    await cdp.send('Page.navigate', { url: 'http://localhost:5173/#/login' }); await waitFor(`!!document.querySelector('.quick-item')`); await hold(0.8)
    start(); await hold(2)
    await click(el('.quick-item', '学员'), '学员快捷进入', 0.2); await waitFor(`location.hash === '#/dashboard' && !!document.querySelector('.page-desc')`); await hold(3)
    await menu('规章问答'); await hold(1)
    for (const [k, wait] of [['A1', 4], ['A2', 3]]) {
      await click(`document.querySelector('.el-main textarea, .el-main input')`, '问答输入框', 0.3); await type(T[k]); await hold(0.5)
      const n = await cdp.eval(`document.querySelector('.el-main').innerText.length`)
      await click(btn('提问'), '提问', 0.2)
      await cut(() => waitFor(`!document.querySelector('.el-main .is-loading') && document.querySelector('.el-main').innerText.includes('这个回答有帮助吗') && document.querySelector('.el-main').innerText.length > ${n + 40}`, 60000, '问答回复'), 1.2)
      if (k === 'A1') { await hold(1.5); await click(`window.__find('.cites .el-collapse-item__header')[0]`, '[S1] 引用', 2) }
      await hold(wait)
    }
    await finish('01-学员-规章问答')
  },
  async 2() {   // 学员：在线考试
    start(); await menu('我的考试'); await hold(1.5)
    await click(btn('开始考试'), '开始考试', 0.8); await hold(1.2); await confirmBox()
    await waitFor(`location.hash.startsWith('#/exam/answer') && document.querySelectorAll('[id^=q]').length > 5`); await hold(2)
    const block = (stem) => `[...document.querySelectorAll('[id^=q]')].find(b => b.innerText.includes(${q(stem)}))`
    const pick = async (stem, opt) => { await click(`[...(${block(stem)}).querySelectorAll('.el-radio, .el-checkbox')].find(o => o.innerText.includes(${q(opt)}))`, opt, 0.6) }
    await pick('车站应急处置应遵循的原则', '先人后物、先控制后处理')
    await pick('首先应当做什么', '按压站台紧急停车按钮')
    await pick('未经谁同意', '行车调度员')
    for (const [stem, ans] of [['处置步骤', T.B1], ['用语规范', T.B2]]) {
      await click(`(${block(stem)}).querySelector('textarea')`, stem, 0.3); await type(ans, 22); await hold(0.4)
    }
    await click(`document.querySelector('.top')`, '页面空白处', 1.5)
    await waitFor(`document.body.innerText.includes('答案已自动保存')`); await hold(1.5)
    // 切到另一个标签页再切回来：页面真实收到 visibilitychange
    const t = await (await fetch(`http://127.0.0.1:${PORT}/json/new?about:blank`, { method: 'PUT' })).json()
    await fetch(`http://127.0.0.1:${PORT}/json/activate/${t.id}`); await sleep(1200)
    await fetch(`http://127.0.0.1:${PORT}/json/activate/${pageId}`); await fetch(`http://127.0.0.1:${PORT}/json/close/${t.id}`)
    await waitFor(`document.body.innerText.includes('切屏 1')`, 10000, '切屏计数'); await nudge(); await hold(2.5)
    await click(btn('交卷'), '交卷', 1); await confirmBox()
    await waitFor(`document.body.innerText.includes('阅卷中')`); await hold(3)
    await finish('02-学员-在线考试')
  },
  async 3() {   // 学员：考核演练与评分报告
    await cdp.send('Page.navigate', { url: 'http://localhost:5173/#/dashboard' }); await waitFor(`!!document.querySelector('.page-desc')`)
    start(); await menu('演练中心'); await hold(2.5)
    await click(el('button', '开始考核'), '开始考核', 1); await hold(1.5); await click(btn('开始', 0, '.el-message-box'), '开始', 0.5)
    await waitFor(`location.hash.startsWith('#/drill/run') && !!document.querySelector('.input textarea')`); await hold(3)
    for (const line of T.C) await drillSay(line)
    await hold(1); await click(btn('结束演练'), '结束演练', 0.3)
    await waitFor(`location.hash.startsWith('#/drill/report') && !!document.querySelector('.score')`); await hold(2.5)
    await cut(() => waitFor(`!document.querySelector('.score').innerText.includes('待评')`, 60000, 'AI 沟通分'), 0.8)
    await hold(3); await scrollMain(420); await hold(3); await scrollMain(420); await hold(2)
    await click(`document.querySelector('.el-collapse-item__header')`, '对话回放', 2.5); await scrollMain(400); await hold(2)
    await finish('03-学员-考核演练与评分报告')
  },
  async 4() {   // 教员：知识库与 AI 出题审核
    start(); await role('教员')
    await menu('知识库文档'); await hold(1.5); await click(btn('查看切片'), '查看切片', 3)
    await click(`window.__find('.el-dialog__headerbtn, .el-drawer__close-btn')[0]`, '关闭', 1)
    await menu('AI 出题审核'); await hold(3)
    await click(btn('通过'), '通过', 2)
    await click(`window.__find('.el-main .el-select').pop()`, '驳回原因', 0.8)
    await click(el('.el-select-dropdown__item', '表述不清', true), '表述不清', 0.6)
    await click(btn('驳回'), '驳回', 2.5)
    await finish('04-教员-知识库与AI出题审核')
  },
  async 5() {   // 教员：试卷与阅卷
    start(); await menu('试卷管理'); await hold(1.5); await click(btn('查看题目'), '查看题目', 2.5)
    await click(`window.__find('.el-dialog__headerbtn, .el-drawer__close-btn')[0]`, '关闭', 1)
    await menu('考试与阅卷'); await hold(1.5)
    await click(`window.__find('.el-table__row')[0]`, '考试行', 1.5)
    await click(btn('复核简答题'), '复核简答题', 3)
    const cnt = () => cdp.eval(`window.__find('button', '确认得分', true).length`)
    const n0 = await cnt(); await click(btn('确认得分', 0), '确认得分1', 1.5)
    await click(btn('确认得分', (await cnt()) < n0 ? 0 : 1), '确认得分2', 1.5)
    await cdp.send('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 }); await cdp.send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 }); await hold(1)
    await click(btn('发布成绩'), '发布成绩', 0.2); await maybeConfirm(); await hold(3)
    await finish('05-教员-试卷与阅卷')
  },
  async 6() {   // 教员：演练成绩确认与改分
    start(); await menu('演练成绩与确认'); await hold(2)
    await click(`[...window.__find('.el-table__row', '考核 #2')[0].querySelectorAll('button')].find(b => b.innerText.includes('评分报告'))`, '张伟考核2', 2)
    await click(btn('确认成绩'), '确认成绩', 2.5)
    await menu('演练成绩与确认'); await hold(1.5)
    await click(`[...window.__find('.el-table__row', '王磊')[0].querySelectorAll('button')].find(b => b.innerText.includes('评分报告'))`, '王磊报告', 2)
    await click(btn('改分'), '改分', 1)
    await click(`window.__find('.el-dialog .el-input-number input')[0]`, '沟通分', 0.2)
    await cdp.eval(`(() => { const i = window.__find('.el-dialog .el-input-number input')[0]; i.select() })()`); await type('18', 6); await hold(0.3)
    await click(`window.__find('.el-dialog textarea')[0]`, '理由', 0.2); await type(T.D, 10); await hold(0.6)
    await click(btn('保存并确认'), '保存并确认', 3)
    await finish('06-教员-演练成绩确认与改分')
  },
  async 7() {   // 培训管理员：审批、评定、扫描
    start(); await role('培训管理员')
    await menu('培训计划与报名审批'); await hold(2)
    await click(btn('通过'), '通过报名', 2)
    await click(btn('资格评定', 0), '资格评定', 1.2); await click(btn('开始评定'), '开始评定', 0.3)
    await cut(() => waitFor(`window.__find('.el-dialog .el-table__row').length >= 5`, 30000, '评定结果'), 0.5); await hold(4)
    await click(`window.__find('.el-dialog__headerbtn')[0]`, '关闭', 1)
    await menu('资格证管理'); await hold(2); await click(btn('到期扫描'), '到期扫描', 3.5)
    await finish('07-培训管理员-审批评定与发证')
  },
  async 8() {   // 学员看证书与消息；部门主管
    start(); await role('学员')
    await menu('我的证书'); await hold(2.5)
    await click(`document.querySelector('.msg-badge .icon-btn')`, '站内消息', 3)
    await click(`window.__find('.el-drawer__close-btn, .el-dialog__headerbtn')[0]`, '关闭', 1)
    await role('部门主管'); await menu('演练成绩'); await hold(3); await menu('资格证书'); await hold(2.5)
    await finish('08-学员证书与部门主管')
  },
  async 9() {   // 系统管理员与降级
    start(); await role('系统管理员')
    await menu('角色与权限'); await hold(3)
    await menu('AI 调用日志与故障开关'); await hold(2)
    await click(`window.__find('.el-main .el-switch')[1]`, '全部故障开关', 2)
    await role('学员'); await menu('演练中心'); await hold(1.5)
    await click(btn('AI 模式练习'), 'AI 模式练习', 1); await click(btn('开始', 0, '.el-message-box'), '开始', 0.5)
    await waitFor(`location.hash.startsWith('#/drill/run') && !!document.querySelector('.input textarea')`); await hold(2)
    await click(`document.querySelector('.input textarea')`, '输入框', 0.3); await type(T.E, 16); await hold(0.4); await click(btn('发送'), '发送', 0.3)
    await cut(() => waitFor(`!!document.querySelector('.opt-group')`, 30000, '剧情树选项'), 0.5); await hold(3)
    await click(`window.__find('.opt-group .el-radio', '立即按压')[0]`, '规范选项', 0.8)
    const m0 = await cdp.eval(`document.querySelectorAll('.msgs > *').length`)
    await click(btn('提交'), '提交', 0.3)
    await cut(() => waitFor(`document.querySelectorAll('.msgs > *').length > ${m0 + 1} && !document.querySelector('.msgs .cursor')`, 30000, '选项回复'), 0.4); await hold(3.5)
    await finish('09-系统管理员-权限与故障降级')
    // 收尾（不录）：关闭故障开关
    await role('系统管理员'); await menu('AI 调用日志与故障开关'); await hold(1)
    if (await cdp.eval(`window.__find('.el-main .el-switch')[1].classList.contains('is-checked')`)) await click(`window.__find('.el-main .el-switch')[1]`, '关闭开关', 1)
  }
}

try {
  for (const k of Object.keys(SEG).map(Number)) if (!ONLY.length || ONLY.includes(k)) { console.log('录制第', k, '段'); await SEG[k]() }
} catch (e) {
  console.error('录制中断：', e.message)
  fs.writeFileSync(path.join(OUT, 'error.png'), Buffer.from((await cdp.send('Page.captureScreenshot')).data, 'base64'))
  process.exitCode = 1
} finally { proc.kill(); await sleep(1500); try { fs.rmSync(TMP, { recursive: true, force: true, maxRetries: 5, retryDelay: 300 }) } catch {} }

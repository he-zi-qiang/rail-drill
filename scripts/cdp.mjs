// 极简 Chrome DevTools Protocol 客户端（录制演示视频用，无第三方依赖）
import { spawn } from 'node:child_process'
export const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

export class CDP {
  constructor(url) {
    this.ws = new WebSocket(url); this.id = 0; this.cb = new Map(); this.handlers = {}
    this.ws.onmessage = (e) => {
      const m = JSON.parse(e.data)
      if (m.id && this.cb.has(m.id)) { const { res, rej } = this.cb.get(m.id); this.cb.delete(m.id); m.error ? rej(new Error(m.error.message)) : res(m.result) }
      else if (m.method) (this.handlers[m.method] || []).forEach((f) => f(m.params))
    }
  }
  open() { return new Promise((r, j) => { this.ws.onopen = r; this.ws.onerror = j }) }
  send(method, params = {}) { const id = ++this.id; this.ws.send(JSON.stringify({ id, method, params })); return new Promise((res, rej) => this.cb.set(id, { res, rej })) }
  on(m, f) { (this.handlers[m] ??= []).push(f) }
  async eval(expr) {
    const r = await this.send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true })
    if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text)
    return r.result.value
  }
}

export async function launch(port, profile, w, h) {
  const chrome = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
  const proc = spawn(chrome, ['--headless=new', `--remote-debugging-port=${port}`, `--user-data-dir=${profile}`, `--window-size=${w},${h}`,
    '--hide-scrollbars', '--mute-audio', '--no-first-run', '--no-default-browser-check', 'about:blank'], { stdio: 'ignore' })
  for (let i = 0; i < 50; i++) { try { await fetch(`http://127.0.0.1:${port}/json/version`); break } catch { await sleep(200) } }
  const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()
  const page = list.find((t) => t.type === 'page')
  const cdp = new CDP(page.webSocketDebuggerUrl); await cdp.open()
  return { proc, cdp, pageId: page.id }
}

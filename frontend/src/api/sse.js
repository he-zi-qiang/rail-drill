// 读取 POST 返回的 SSE 事件流（fetch + ReadableStream，规划文档 ADR-05：不使用 EventSource，不自动重连）
import { useUserStore } from '@/stores/user'

export async function streamPost(url, body, onEvent) {
  const store = useUserStore()
  const resp = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + store.token },
    body: JSON.stringify(body)
  })
  if (!resp.ok || !resp.headers.get('content-type')?.includes('text/event-stream')) {
    const t = await resp.text()
    let msg = '请求失败'
    try { msg = JSON.parse(t).msg || msg } catch (e) { /* 非 JSON */ }
    throw new Error(msg)
  }
  const reader = resp.body.getReader()
  const dec = new TextDecoder()
  let buf = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) break
    buf += dec.decode(value, { stream: true })
    const blocks = buf.split('\n\n')
    buf = blocks.pop()
    for (const b of blocks) {
      const ev = /event:(\w+)/.exec(b)?.[1]
      const raw = /data:(.*)/.exec(b)?.[1]
      if (ev) onEvent(ev, raw ? JSON.parse(raw) : null)
    }
  }
}

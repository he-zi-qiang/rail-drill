// AI 调用网关（M8）模拟数据：ai_call_log 的 scene_code、provider、status、fallback_level 等；
// 故障演示开关为 sys_config 的 ai.fault.primary、ai.fault.all（规划文档 6.2 节）。只存摘要，不含姓名、工号、部门。

export const faultSwitches = [
  {
    key: 'ai.fault.primary', label: '模拟主模型故障', value: false,
    desc: '短路 6 个对话场景的主模型 deepseek-flash，直接切换百炼备用，日志记 FALLBACK；不计入熔断。'
  },
  {
    key: 'ai.fault.all', label: '模拟全部模型故障', value: false,
    desc: '短路两家全部模型（含 EMBED），7 个场景全部走业务降级：演练切剧情树、问答展示条款原文、出题任务失败等。'
  }
]

export const circuit = [
  { provider: 'deepseek', name: 'DeepSeek（主）', models: 'deepseek-flash', failCount: 0, state: 'CLOSED' },
  { provider: 'bailian', name: '阿里云百炼（备用 + 向量）', models: 'qwen-plus / qwen-flash / text-embedding-v4', failCount: 1, state: 'CLOSED' }
]

export const aiStats = { today: 428, successRate: '98.6%', fallback: 6, failed: 0, avgLatency: 1260, tokens: '61.2 万' }

export const logs = [
  { id: '90418', time: '2026-11-09 09:32:18', scene: 'KB_QA', provider: 'deepseek', model: 'deepseek-flash', status: 'SUCCESS', fallbackLevel: 0, inTokens: 1864, outTokens: 212, latency: 1830, firstToken: 640, traceId: 'a3f9c1e07b', summary: '问：向行调报告应包括哪些内容 / 检索 Top-5 YA01-3.2 等' },
  { id: '90417', time: '2026-11-09 09:31:55', scene: 'DRILL_ROLE', provider: 'bailian', model: 'qwen-plus', status: 'FALLBACK', fallbackLevel: 1, inTokens: 1122, outTokens: 38, latency: 11240, firstToken: 10870, traceId: '7c21d0a94e', summary: '主模型首字超时 10s，切备用；角色=行车调度员，节点 2' },
  { id: '90416', time: '2026-11-09 09:31:53', scene: 'DRILL_ACTION', provider: 'deepseek', model: 'deepseek-flash', status: 'SUCCESS', fallbackLevel: 0, inTokens: 986, outTokens: 64, latency: 1420, firstToken: null, traceId: '7c21d0a94e', summary: '候选 A03/A04/V02，命中 A04=false，offTopic=false' },
  { id: '90415', time: '2026-11-09 09:30:02', scene: 'EMBED', provider: 'bailian', model: 'text-embedding-v4', status: 'SUCCESS', fallbackLevel: 0, inTokens: 32, outTokens: 0, latency: 310, firstToken: null, traceId: 'a3f9c1e07b', summary: '问题向量化 1 条，1024 维' },
  { id: '90414', time: '2026-11-09 09:26:41', scene: 'QGEN', provider: 'deepseek', model: 'deepseek-flash', status: 'SUCCESS', fallbackLevel: 0, inTokens: 2410, outTokens: 1176, latency: 18650, firstToken: null, traceId: '5be80c3d12', summary: '任务 #37 第 1 批 3 题，校验通过 3 题' },
  { id: '90413', time: '2026-11-09 09:21:30', scene: 'DRILL_SCORE', provider: 'deepseek', model: 'deepseek-flash', status: 'SUCCESS', fallbackLevel: 0, inTokens: 3528, outTokens: 402, latency: 9120, firstToken: null, traceId: '2d47f6a8b3', summary: '记录 1851 沟通分 22，额外扣分建议 2 条保留 1 条' },
  { id: '90412', time: '2026-11-09 09:18:07', scene: 'GRADE_SUBJ', provider: 'bailian', model: 'qwen-plus', status: 'FALLBACK', fallbackLevel: 1, inTokens: 1290, outTokens: 230, latency: 6480, firstToken: null, traceId: 'e19a5c7f60', summary: '主模型 JSON 为空，纠错重试仍失败，切备用；4 个要点' },
  { id: '90411', time: '2026-11-09 09:12:44', scene: 'DRILL_ROLE', provider: 'deepseek', model: 'deepseek-flash', status: 'SUCCESS', fallbackLevel: 0, inTokens: 1046, outTokens: 41, latency: 2310, firstToken: 820, traceId: '91c3b7e2d5', summary: '角色=乘客，节点 1，台词 26 字' },
  { id: '90410', time: '2026-11-09 08:57:19', scene: 'KB_QA', provider: '-', model: '-', status: 'FAILED', fallbackLevel: null, inTokens: 0, outTokens: 0, latency: 2, firstToken: null, traceId: '0f6e2a4c88', summary: 'ai.fault.all 演示：全部短路，业务降级为展示条款原文' }
]

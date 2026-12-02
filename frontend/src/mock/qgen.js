// AI 智能出题（M5）模拟数据：ai_question_task 状态 PENDING → RUNNING → DONE / FAILED；
// AI 题以 source=AI、review_status=PENDING 写入 question，校验规则见规划文档表 6-5。

export const tasks = [
  { id: '37', kp: '服务用语', qType: 'SINGLE', count: 6, difficulty: 1, status: 'RUNNING', progress: 3, createdAt: '2026-11-09 09:26', createdBy: '陈立新' },
  { id: '36', kp: '站台门夹人夹物', qType: 'SINGLE', count: 5, difficulty: 2, status: 'DONE', progress: 5, createdAt: '2026-11-09 09:10', createdBy: '陈立新', pending: 5 },
  { id: '35', kp: '初期火灾扑救', qType: 'MULTI', count: 4, difficulty: 3, status: 'DONE', progress: 4, createdAt: '2026-11-06 16:20', createdBy: '赵晓燕', pending: 0 },
  { id: '33', kp: '应急演练管理', qType: 'SINGLE', count: 3, difficulty: 2, status: 'FAILED', progress: 0, createdAt: '2026-11-05 10:02', createdBy: '赵晓燕', error: '关联条款不足（可用片段 2 个，少于 3 个）' }
]

export const TASK_STATUS = {
  PENDING: { label: '排队中', tag: 'info' },
  RUNNING: { label: '生成中', tag: 'primary' },
  DONE: { label: '已完成', tag: 'success' },
  FAILED: { label: '失败', tag: 'danger' }
}

const ok = (name, detail) => ({ name, pass: true, detail })

export const pendingQuestions = [
  {
    id: '1103', taskId: '36', qType: 'SINGLE', difficulty: 2, kp: '站台门夹人夹物',
    stem: '处置站台门夹人夹物期间，安抚乘客的主要方式是（ ）。',
    options: [
      { key: 'A', text: '通过客运广播或现场喊话安抚乘客' },
      { key: 'B', text: '在站台张贴书面告示' },
      { key: 'C', text: '在服务台登记乘客信息' },
      { key: 'D', text: '向乘客发送手机短信' }
    ],
    answer: 'A',
    analysis: '预案规定处置期间应通过客运广播或现场喊话安抚乘客，并提示乘客远离站台门、注意安全。',
    sourceChunkId: 'YA01-3.5',
    sourceQuote: '处置期间应通过客运广播或现场喊话安抚乘客',
    checks: [
      ok('字段完整', 'type、stem、options、answer、analysis、difficulty、sourceChunkId、sourceQuote 齐全，题型与难度与任务一致'),
      ok('选项规范', '单选题恰 4 个选项 A～D'),
      ok('答案合法', '恰 1 个答案，且在选项键中'),
      ok('出处可追溯', 'sourceQuote 归一化后是 YA01-3.5 片段的子串'),
      ok('疑似重复', '与已有题干最高相似度 0.71，低于 0.92')
    ]
  },
  {
    id: '1104', taskId: '36', qType: 'SINGLE', difficulty: 2, kp: '站台门夹人夹物',
    stem: '取消站台紧急停车前，站务员必须取得（ ）的同意。',
    options: [
      { key: 'A', text: '值班站长' },
      { key: 'B', text: '行车调度员' },
      { key: 'C', text: '列车司机' },
      { key: 'D', text: '车控室值班员' }
    ],
    answer: 'B',
    analysis: '紧急停车须经行车调度员同意后方可取消，严禁擅自取消。',
    sourceChunkId: 'YA01-3.4',
    sourceQuote: '紧急停车须经行车调度员同意后方可取消',
    checks: [
      ok('字段完整', '字段齐全'), ok('选项规范', '恰 4 个选项'), ok('答案合法', '答案 B 在选项中'),
      ok('出处可追溯', 'sourceQuote 是 YA01-3.4 片段的子串'), ok('疑似重复', '最高相似度 0.64')
    ]
  },
  {
    id: '1105', taskId: '36', qType: 'SINGLE', difficulty: 2, kp: '站台门夹人夹物', duplicate: { id: '1031', similarity: 0.93 },
    stem: '发现站台门夹人夹物时，站务人员应首先采取的措施是（ ）。',
    options: [
      { key: 'A', text: '按压就近的站台紧急停车按钮' },
      { key: 'B', text: '用力拉出被夹物品' },
      { key: 'C', text: '通知乘客改乘下一班车' },
      { key: 'D', text: '先查阅处置手册' }
    ],
    answer: 'A',
    analysis: '发现站台门夹人夹物时，应立即按压就近的站台紧急停车按钮，阻止列车启动。',
    sourceChunkId: 'YA01-3.1',
    sourceQuote: '立即按压就近的站台紧急停车按钮，阻止列车启动',
    checks: [
      ok('字段完整', '字段齐全'), ok('选项规范', '恰 4 个选项'), ok('答案合法', '答案 A 在选项中'),
      ok('出处可追溯', 'sourceQuote 是 YA01-3.1 片段的子串'),
      { name: '疑似重复', pass: false, warn: true, detail: '与题目 #1031 相似度 0.93（≥ 0.92），不丢弃，交教员判断' }
    ]
  },
  {
    id: '1106', taskId: '36', qType: 'SINGLE', difficulty: 2, kp: '站台门夹人夹物',
    stem: '向行车调度员报告站台门夹人夹物时，下列不属于预案要求报告内容的是（ ）。',
    options: [
      { key: 'A', text: '车站名称' },
      { key: 'B', text: '站台门编号' },
      { key: 'C', text: '已采取的措施' },
      { key: 'D', text: '被夹乘客的工作单位' }
    ],
    answer: 'D',
    analysis: '报告内容包括车站名称、上下行、站台门编号、人员状况和已采取的措施，不含乘客个人信息。',
    sourceChunkId: 'YA01-3.2',
    sourceQuote: '报告内容包括车站名称、上下行、站台门编号、人员状况和已采取的措施',
    checks: [
      ok('字段完整', '字段齐全'), ok('选项规范', '恰 4 个选项'), ok('答案合法', '答案 D 在选项中'),
      ok('出处可追溯', 'sourceQuote 是 YA01-3.2 片段的子串'), ok('疑似重复', '最高相似度 0.78')
    ]
  },
  {
    id: '1107', taskId: '36', qType: 'SINGLE', difficulty: 2, kp: '站台门夹人夹物',
    stem: '协助乘客取出被夹物品时，下列做法正确的是（ ）。',
    options: [
      { key: 'A', text: '在确保安全的前提下协助取出，严禁强行拉拽' },
      { key: 'B', text: '立即用力把物品拉出' },
      { key: 'C', text: '让乘客自行处理' },
      { key: 'D', text: '等列车开走后再取' }
    ],
    answer: 'A',
    analysis: '应在确保安全的前提下协助乘客脱离或取出物品，严禁强行拉拽。',
    sourceChunkId: 'YA01-3.3',
    sourceQuote: '在确保安全的前提下协助乘客脱离或取出物品，严禁强行拉拽',
    checks: [
      ok('字段完整', '字段齐全'), ok('选项规范', '恰 4 个选项'), ok('答案合法', '答案 A 在选项中'),
      ok('出处可追溯', 'sourceQuote 是 YA01-3.3 片段的子串'), ok('疑似重复', '最高相似度 0.69')
    ]
  }
]

export const qgenStats = { reviewed: 41, approved: 31, rate: '75.6%' }

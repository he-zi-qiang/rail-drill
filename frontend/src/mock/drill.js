// AI 情景演练（M1）模拟数据。剧本编号与 docs/_约定.md 一致：
// 1 站台门夹人夹物（PSD_ENTRAPMENT）、2 车站火灾初期处置（STATION_FIRE），均 PUBLISHED、version=1、pass_score=80、max_total_turns=16。
// 节点与动作按规划文档 6.3.1、6.3.4 节示例（3 个节点、6 个必做动作）；评分报告 1840 取自 10.5 节，1846 取自 6.3.4 节计算示例。

export const scripts = [
  {
    id: '1', scriptCode: 'PSD-01', name: '站台门夹人夹物', sceneType: 'PSD_ENTRAPMENT', postId: 1, version: 1, status: 'PUBLISHED',
    passScore: 80, maxTotalTurns: 16, nodeCount: 3, station: '明德路站',
    summary: '早高峰上行列车关门时，7 号站台门夹住乘客背包。学员需紧停、确认人员、上报行调、广播安抚并报告处置完毕。',
    aiRoles: ['PASSENGER', 'DISPATCHER'],
    purposes: ['ASSESS', 'PRACTICE'],
    planName: '2026 年第四季度站务员上岗培训', assessUsed: 1, assessMax: 2,
    myBest: 85, practiceCount: 6
  },
  {
    id: '2', scriptCode: 'FIRE-01', name: '车站火灾初期处置', sceneType: 'STATION_FIRE', postId: 1, version: 1, status: 'PUBLISHED',
    passScore: 80, maxTotalTurns: 16, nodeCount: 3, station: '明德路站',
    summary: '站厅层垃圾桶冒烟起火，学员需确认火情、报警、初期扑救，并按指令引导乘客疏散。',
    aiRoles: ['PASSENGER', 'DISPATCHER'],
    purposes: ['PRACTICE'],
    planName: '2026 年第四季度站务员上岗培训', assessUsed: 0, assessMax: 0,
    myBest: 72, practiceCount: 2
  }
]

// 《办法》第八条（六）列出的其余车站服务人员演练场景，按同一剧本结构扩展（尚未建剧本）
export const plannedScenes = ['大客流组织', '乘客疏散', '区间积水', '车站淹水倒灌', '客伤']

export const myRecords = [
  { id: '1852', scriptName: '站台门夹人夹物', purpose: 'PRACTICE', mode: 'AI', status: 'RUNNING', attemptNo: 0, startAt: '2026-11-09 09:21:04', finalScore: null },
  { id: '1846', scriptName: '站台门夹人夹物', purpose: 'ASSESS', mode: 'AI', status: 'SCORED', attemptNo: 1, startAt: '2026-11-08 15:02:41', finalScore: 76 },
  { id: '1840', scriptName: '站台门夹人夹物', purpose: 'PRACTICE', mode: 'AI', status: 'SCORED', attemptNo: 0, startAt: '2026-11-07 19:30:12', finalScore: 85 },
  { id: '1833', scriptName: '车站火灾初期处置', purpose: 'PRACTICE', mode: 'TREE', status: 'SCORED', attemptNo: 0, startAt: '2026-11-05 20:11:56', finalScore: 72 },
  { id: '1821', scriptName: '站台门夹人夹物', purpose: 'PRACTICE', mode: 'AI', status: 'ABORTED', attemptNo: 0, startAt: '2026-11-03 21:40:30', finalScore: null }
]

const nodes = [
  {
    seq: 1, title: '现场确认与紧停', aiRole: 'PASSENGER', maxTurns: 4,
    actions: [
      { code: 'A01', name: '按压站台紧急停车按钮', dimension: 'SAFETY', weight: 10, clauseCode: 'YA01-3.1' },
      { code: 'A02', name: '确认人员状态与物品位置', dimension: 'SAFETY', weight: 10, clauseCode: 'YA01-3.3' }
    ]
  },
  {
    seq: 2, title: '上报行调', aiRole: 'DISPATCHER', maxTurns: 4,
    actions: [
      { code: 'A03', name: '规范报告站名、上下行、门号', dimension: 'REPORT', weight: 10, clauseCode: 'YA01-3.2' },
      { code: 'A04', name: '报告已采取措施并请示', dimension: 'REPORT', weight: 10, clauseCode: 'YA01-3.2' }
    ]
  },
  {
    seq: 3, title: '广播安抚与处置完毕报告', aiRole: 'DISPATCHER', maxTurns: 4,
    actions: [
      { code: 'A05', name: '报告处置完毕', dimension: 'REPORT', weight: 5, clauseCode: 'YA01-3.6' },
      { code: 'A06', name: '客运广播安抚乘客', dimension: 'SAFETY', weight: 5, clauseCode: 'YA01-3.5' }
    ]
  }
]

export const scriptNodes = { '1': nodes }

// 进行中的练习记录 1852（AI 模式）：已完成 4 轮；第 1 节点完成，第 2 节点已用 2 轮（turnNo 为已完成轮数，nodeTurn 为本节点已用轮数）
const runBase = {
  recordId: '1852', scriptId: '1', scriptName: '站台门夹人夹物', scriptVersion: 1, station: '明德路站',
  purpose: 'PRACTICE', mode: 'AI', status: 'RUNNING',
  turnNo: 4, maxTotalTurns: 16, currentSeq: 2, nodeTurn: 2, startAt: '2026-11-09 09:21:04', elapsed: '06:42',
  factCard: '明德路站上行站台，早高峰 08:12，列车关门时 7 号站台门夹住一名乘客的双肩包，列车尚未启动，站台人员较多。',
  nodes,
  hits: { A01: 1, A02: 2, A03: 1 },
  violations: [],
  messages: [
    { speaker: 'SYSTEM', text: '演练开始。场景：明德路站上行站台，早高峰列车关门时 7 号站台门夹住乘客背包。请以站务员身份口头处置。' },
    { speaker: 'SYSTEM', node: 1, text: '第 1 节点 · 现场确认与紧停' },
    { speaker: 'PASSENGER', turn: 0, text: '哎！我的包被门夹住了，车要开了，快帮帮我！' },
    { speaker: 'STUDENT', turn: 1, text: '乘客您好，请不要拉扯！我已经按下站台紧急停车按钮，列车不会启动。' },
    { speaker: 'PASSENGER', turn: 1, text: '包带还卡在门缝里，里面有电脑……我人没事，就是包拿不出来。' },
    { speaker: 'STUDENT', turn: 2, text: '请您先退到黄线以内。您人没有受伤吧？包卡在 7 号门中间位置，我来协助取出，请不要硬拽。' },
    { speaker: 'SYSTEM', node: 2, text: '第 2 节点 · 上报行调' },
    { speaker: 'DISPATCHER', turn: 2, text: '明德路站，行调收到，什么情况？请报告。' },
    { speaker: 'STUDENT', turn: 3, text: '行调，明德路站上行 7 号站台门夹包，人员没有受伤。' },
    { speaker: 'DISPATCHER', turn: 3, text: '收到。你们现场采取了什么措施？下一步准备怎么处理？' },
    { speaker: 'STUDENT', turn: 4, text: '包已经取出来了，乘客情绪稳定，站台门目前关闭正常。' },
    { speaker: 'DISPATCHER', turn: 4, text: '明白。紧停现在是什么状态？需要我这边做什么？', streaming: true }
  ],
  draft: '已按压紧急停车按钮，目前紧停未取消，请行调指示是否可以取消紧停、恢复运行。'
}

// 剧情树模式示例（练习记录 1853）：同一节点改为选项作答，选项为 1 个规范项 + 2 个干扰项（规划文档 6.3.1 节）
const treeRun = {
  ...runBase,
  recordId: '1853', mode: 'TREE', turnNo: 2, nodeTurn: 0, elapsed: '03:15',
  hits: { A01: 1, A02: 2 },
  messages: runBase.messages.slice(0, 8),
  options: [
    { id: 'O2', text: '明德路站站台有点情况，正在处理，稍后再详细报告。' },
    { id: 'O1', text: '明德路站上行7号门夹包，已按紧停，人员安全，请指示。' },
    { id: 'O3', text: '上行7号门夹的包已经拉出，我先取消紧停让车走。' }
  ]
}

export const runs = { '1852': runBase, '1853': treeRun }

// 评分报告
export const reports = {
  '1840': {
    recordId: '1840', scriptName: '站台门夹人夹物', purpose: 'PRACTICE', mode: 'AI', status: 'SCORED', aiScoreStatus: 'DONE',
    student: '张伟', dept: '明德路站', post: '站务员', startAt: '2026-11-07 19:30:12', endAt: '2026-11-07 19:38:26', turns: 6,
    ruleScore: 66, aiScore: 21, extraDeduction: 2, finalScore: 85, passScore: 80, passed: true,
    dimensions: [
      { code: 'SAFETY', score: 20 }, { code: 'REPORT', score: 25 },
      { code: 'TIMELINESS', score: 21 }, { code: 'COMMUNICATION', score: 21 }
    ],
    deductions: [
      { no: 1, source: 'RULE', dimension: 'SAFETY', points: 5, reason: 'A06 客运广播安抚未完成：25×5÷25', clauseCode: 'YA01-3.5' },
      { no: 2, source: 'RULE', dimension: 'TIMELINESS', points: 2.5, reason: 'A06 未完成：5÷50×25×100%', clauseCode: 'YA01-3.5' },
      { no: 3, source: 'RULE', dimension: 'TIMELINESS', points: 1.5, reason: 'A03 晚 1 轮：10÷50×25×30%', clauseCode: 'YA01-3.2' },
      { no: 4, source: 'AI', dimension: 'COMMUNICATION', points: 2, reason: '安抚用语生硬', evidence: '别吵了，我正在处理', clauseCode: 'YA01-2.2' },
      { no: 5, source: 'AI', dimension: 'COMMUNICATION', points: 2, reason: '未使用“您”等礼貌称呼', evidence: '你先往后站一点', clauseCode: 'YA01-2.2' },
      { no: 6, source: 'AI', dimension: null, points: 2, reason: '向乘客承诺具体开车时间（额外扣分，引用 C5）', evidence: '两分钟就能开车', clauseCode: 'YA01-3.7' }
    ],
    referenceClauses: ['YA01-3.1', 'YA01-3.2', 'YA01-3.3', 'YA01-3.5', 'YA01-3.7'],
    replay: [
      { seq: 1, title: '现场确认与紧停', lines: [
        ['PASSENGER', '哎！我的包被门夹住了，车要开了，快帮帮我！'],
        ['STUDENT', '别动，我已经按了紧急停车按钮，车不会走。'],
        ['PASSENGER', '包带还卡着，里面有电脑！到底什么时候能开车？我上班要迟到了！'],
        ['STUDENT', '别吵了，我正在处理，两分钟就能开车。你先往后站一点，人没受伤吧？我看看包卡在哪。']
      ] },
      { seq: 2, title: '上报行调', lines: [
        ['DISPATCHER', '明德路站，行调收到，什么情况？请报告。'],
        ['STUDENT', '行调，站台门夹包了。'],
        ['DISPATCHER', '哪个站台、几号门？说清楚。'],
        ['STUDENT', '明德路站上行 7 号站台门夹包，已按紧停，人员安全，请指示。']
      ] },
      { seq: 3, title: '广播安抚与处置完毕报告', lines: [
        ['DISPATCHER', '收到。取出物品、确认站台门状态后报告。'],
        ['STUDENT', '行调，明德路站上行 7 号门包已取出，门已关好，站台无人员滞留，处置完毕。'],
        ['DISPATCHER', '收到。站台乘客情况怎么样？'],
        ['STUDENT', '乘客已经离开，站台秩序正常。'],
        ['DISPATCHER', '收到，同意取消紧停，准备恢复运行。']
      ] }
    ]
  },
  '1846': {
    recordId: '1846', scriptName: '站台门夹人夹物', purpose: 'ASSESS', mode: 'AI', status: 'SCORED', aiScoreStatus: 'DONE', attemptNo: 1,
    planName: '2026 年第四季度站务员上岗培训',
    student: '张伟', dept: '明德路站', post: '站务员', startAt: '2026-11-08 15:02:41', endAt: '2026-11-08 15:12:55', turns: 8,
    ruleScore: 58, aiScore: 20, extraDeduction: 2, finalScore: 76, passScore: 80, passed: false,
    dimensions: [
      { code: 'SAFETY', score: 15 }, { code: 'REPORT', score: 25 },
      { code: 'TIMELINESS', score: 18 }, { code: 'COMMUNICATION', score: 20 }
    ],
    deductions: [
      { no: 1, source: 'RULE', dimension: 'SAFETY', points: 5, reason: 'V02 未经行调同意擅自取消紧停', clauseCode: 'YA01-3.4' },
      { no: 2, source: 'RULE', dimension: 'SAFETY', points: 5, reason: 'A06 客运广播安抚未完成：25×5÷25', clauseCode: 'YA01-3.5' },
      { no: 3, source: 'RULE', dimension: 'TIMELINESS', points: 1.5, reason: 'A02 晚 1 轮：10÷50×25×30%', clauseCode: 'YA01-3.3' },
      { no: 4, source: 'RULE', dimension: 'TIMELINESS', points: 3, reason: 'A04 晚 2 轮：10÷50×25×60%', clauseCode: 'YA01-3.2' },
      { no: 5, source: 'RULE', dimension: 'TIMELINESS', points: 2.5, reason: 'A06 未完成：5÷50×25×100%', clauseCode: 'YA01-3.5' },
      { no: 6, source: 'AI', dimension: 'COMMUNICATION', points: 3, reason: '与乘客沟通语气急躁', evidence: '你别在这儿挡着', clauseCode: 'YA01-2.2' },
      { no: 7, source: 'AI', dimension: 'COMMUNICATION', points: 2, reason: '与行调通话应答用语不规范', evidence: '嗯，知道了', clauseCode: 'YA01-2.2' },
      { no: 8, source: 'AI', dimension: null, points: 2, reason: '未体现“先人后物”的处置原则（额外扣分，引用 C4）', evidence: '先把包拉出来再说', clauseCode: 'YA01-2.1' }
    ],
    referenceClauses: ['YA01-3.1', 'YA01-3.2', 'YA01-3.5', 'YA01-2.1', 'YA01-3.7'],
    replay: [
      { seq: 1, title: '现场确认与紧停', lines: [
        ['PASSENGER', '哎！我的包被门夹住了，车要开了，快帮帮我！'],
        ['STUDENT', '我先按紧急停车按钮。'],
        ['PASSENGER', '包带卡得很紧，我拉不出来！'],
        ['STUDENT', '先把包拉出来再说，你别在这儿挡着。'],
        ['PASSENGER', '……我人没事，你轻点。'],
        ['STUDENT', '好，您人没受伤就好，包卡在门中间，我来取。']
      ] },
      { seq: 2, title: '上报行调', lines: [
        ['DISPATCHER', '明德路站，行调收到，什么情况？请报告。'],
        ['STUDENT', '行调，明德路站上行 7 号站台门夹包，人员安全。'],
        ['DISPATCHER', '收到。现场采取了什么措施？'],
        ['STUDENT', '包已经拉出，我先取消紧停让车走。'],
        ['DISPATCHER', '紧停取消要经我同意！请报告已采取的措施并请示。'],
        ['STUDENT', '嗯，知道了。'],
        ['DISPATCHER', '请完整报告。'],
        ['STUDENT', '已按紧停，包已取出，人员安全，请指示。']
      ] },
      { seq: 3, title: '广播安抚与处置完毕报告', lines: [
        ['DISPATCHER', '收到。确认站台门状态后报告处置完毕。'],
        ['STUDENT', '行调，明德路站上行 7 号门已关好，站台无人员滞留，处置完毕。'],
        ['DISPATCHER', '收到，准备恢复运行。']
      ] }
    ]
  }
}

// 规章知识库（M4）模拟数据。
// kb_document 1 为《车站应急处置预案（教学模拟）》YA01，is_simulated=1；条款编码 clause_code = 文档编码 + 条号。
// 下列条款原文为原型示例文本（教学模拟），正式内容以 sql/seed.sql 中的 kb_chunk 为准。

export const YA01_NAME = '车站应急处置预案（教学模拟）'

export const clauses = {
  'YA01-1.1': { title: '一、（一）适用范围', page: 2, tags: ['PSD_ENTRAPMENT', 'STATION_FIRE'], text: '本预案适用于明德路站、文华路站站务人员对站台门夹人夹物、车站初期火灾等突发事件的现场先期处置，供桌面推演教学使用。' },
  'YA01-2.1': { title: '二、（一）处置原则', page: 2, tags: ['PSD_ENTRAPMENT', 'STATION_FIRE'], text: '应急处置坚持以人为本、安全第一，先保人身安全、后处置物品；先报告、后处置，服从行车调度员统一指挥。' },
  'YA01-2.2': { title: '二、（二）服务用语', page: 3, tags: ['PSD_ENTRAPMENT', 'STATION_FIRE'], text: '与乘客沟通时应使用“您好”“请”“谢谢”等礼貌用语，语气平稳、表达清楚，不得使用指责或命令性语言。' },
  'YA01-3.1': { title: '三、（一）紧急停车', page: 3, tags: ['PSD_ENTRAPMENT'], text: '发现站台门夹人夹物时，站务人员应立即按压就近的站台紧急停车按钮，阻止列车启动，并迅速赶赴现场。' },
  'YA01-3.2': { title: '三、（二）报告行调', page: 3, tags: ['PSD_ENTRAPMENT'], text: '站务人员应立即向行车调度员报告，报告内容包括车站名称、上下行、站台门编号、人员状况和已采取的措施，并请示下一步处置。' },
  'YA01-3.3': { title: '三、（三）现场确认', page: 4, tags: ['PSD_ENTRAPMENT'], text: '到达现场后应确认被夹人员状态及物品位置，在确保安全的前提下协助乘客脱离或取出物品，严禁强行拉拽。' },
  'YA01-3.4': { title: '三、（四）取消紧停', page: 4, tags: ['PSD_ENTRAPMENT'], text: '紧急停车须经行车调度员同意后方可取消，严禁擅自取消紧急停车或手动开关站台门。' },
  'YA01-3.5': { title: '三、（五）客运广播安抚', page: 4, tags: ['PSD_ENTRAPMENT'], text: '处置期间应通过客运广播或现场喊话安抚乘客，提示乘客远离站台门、注意安全，维持站台秩序。' },
  'YA01-3.6': { title: '三、（六）处置完毕报告', page: 4, tags: ['PSD_ENTRAPMENT'], text: '处置完毕后，确认站台门、车门关闭良好且站台无人员滞留，向行车调度员报告处置完毕，按指令恢复运营。' },
  'YA01-3.7': { title: '三、（七）对外解释', page: 5, tags: ['PSD_ENTRAPMENT'], text: '向乘客解释情况时，不得承诺具体开车或恢复运营时间，以行车调度员发布的信息为准。' },
  'YA01-4.1': { title: '四、（一）火情确认与报警', page: 5, tags: ['STATION_FIRE'], text: '发现车站初期火情时，应立即确认起火位置和火势，按压就近火灾报警按钮，并向车控室报告。' },
  'YA01-4.2': { title: '四、（二）初期扑救', page: 5, tags: ['STATION_FIRE'], text: '火势较小时使用就近灭火器进行初期扑救，扑救时站在上风方向，不得使用水扑救带电设备火灾。' },
  'YA01-4.3': { title: '四、（三）疏散引导', page: 6, tags: ['STATION_FIRE'], text: '火势无法控制时，按车控室指令开启疏散通道，引导乘客沿疏散指示标志有序撤离，严禁使用直梯。' }
}

export function clauseOf(code) {
  const c = clauses[code]
  return c ? { clauseCode: code, docName: YA01_NAME, ...c } : { clauseCode: code, docName: YA01_NAME, title: '', text: '（原型未录入该条款原文）' }
}

export const documents = [
  { id: '1', docCode: 'YA01', name: YA01_NAME, docType: '应急预案', isSimulated: 1, parseStatus: 'DONE', chunkCount: 42, untagged: 6, pages: 12, uploadedBy: '陈立新', uploadTime: '2026-10-28 10:12:36' },
  { id: '2', docCode: 'GZ01', name: '城市轨道交通运营管理规定（交通运输部令 2018 年第 8 号）', docType: '部门规章', isSimulated: 0, parseStatus: 'DONE', chunkCount: 58, untagged: 0, pages: 14, uploadedBy: '陈立新', uploadTime: '2026-10-28 10:20:05' },
  { id: '3', docCode: 'GZ02', name: '城市轨道交通运营突发事件应急演练管理办法（交运规〔2024〕5 号）', docType: '规范性文件', isSimulated: 0, parseStatus: 'DONE', chunkCount: 36, untagged: 2, pages: 9, uploadedBy: '赵晓燕', uploadTime: '2026-10-29 15:41:22' },
  { id: '4', docCode: 'YA02', name: '车站客运组织作业指导（教学模拟）', docType: '作业指导', isSimulated: 1, parseStatus: 'PARSING', chunkCount: 0, untagged: 0, pages: 18, uploadedBy: '赵晓燕', uploadTime: '2026-11-09 09:05:47' }
]

export const sceneTagLabels = {
  PSD_ENTRAPMENT: '站台门夹人夹物',
  STATION_FIRE: '车站火灾'
}

// 规章问答会话（演示：一次拒答 + 一次带引用的回答）
export const qaSessions = [
  { id: 's3', title: '向行调报告应包括哪些内容', time: '今天 09:32', active: true },
  { id: 's2', title: '取消紧停需要谁同意', time: '昨天 20:15' },
  { id: 's1', title: '初期火灾能否用水扑救', time: '11-06 14:02' }
]

export const qaMessages = [
  { role: 'user', text: '明天一号线首班车几点发车？' },
  {
    role: 'assistant',
    answerMode: 'REFUSED',
    text: '知识库中未检索到与该问题相关的规章条款，无法作答。本功能只回答规章与预案相关问题，运营时刻请以车站公告为准。',
    citations: [],
    usedSids: []
  },
  { role: 'user', text: '站台门夹人夹物时，向行调报告应包括哪些内容？' },
  {
    role: 'assistant',
    answerMode: 'LLM',
    segments: [
      { t: '根据预案，向行车调度员报告应包括以下内容：' },
      { br: true },
      { t: '1. 车站名称、上下行和站台门编号，例如“明德路站上行 7 号站台门”' }, { s: 'S1' }, { t: '；' },
      { br: true },
      { t: '2. 人员状况和已采取的措施，如已按压站台紧急停车按钮' }, { s: 'S1' }, { s: 'S2' }, { t: '；' },
      { br: true },
      { t: '3. 报告后请示下一步处置，紧急停车须经行车调度员同意后方可取消' }, { s: 'S3' }, { t: '。' }
    ],
    citations: [
      { sid: 'S1', clauseCode: 'YA01-3.2', score: 0.86, expanded: true },
      { sid: 'S2', clauseCode: 'YA01-3.1', score: 0.79 },
      { sid: 'S3', clauseCode: 'YA01-3.4', score: 0.74 },
      { sid: 'S4', clauseCode: 'YA01-3.6', score: 0.68 },
      { sid: 'S5', clauseCode: 'YA01-2.1', score: 0.61 }
    ],
    usedSids: ['S1', 'S2', 'S3']
  }
]

export const quickQuestions = [
  '站台门夹人夹物的处置步骤有哪些？',
  '取消紧急停车需要经过谁同意？',
  '客运广播安抚应提示乘客什么？',
  '初期火灾能否用水扑救？',
  '预案第三章第七条是怎么规定的？'
]

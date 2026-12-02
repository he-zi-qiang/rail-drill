// 专项练习（M6-F06）模拟数据：只抽 APPROVED 客观题，即时判分并显示解析，不计成绩。

export const practiceSession = {
  kp: '站台门夹人夹物',
  qType: 'SINGLE',
  total: 10,
  done: 6,
  correct: 5,
  current: {
    no: 7,
    qType: 'SINGLE',
    difficulty: 2,
    stem: '站台门夹人夹物处置完毕后，向行车调度员报告前应确认的事项不包括（ ）。',
    options: [
      { key: 'A', text: '站台门关闭良好' },
      { key: 'B', text: '车门关闭良好' },
      { key: 'C', text: '站台无人员滞留' },
      { key: 'D', text: '当日进站客流统计' }
    ],
    answer: 'D',
    userAnswer: 'C',
    analysis: '预案规定处置完毕后应确认站台门、车门关闭良好且站台无人员滞留，再向行车调度员报告处置完毕；客流统计与本次处置无关。',
    clauseCode: 'YA01-3.6'
  },
  history: [
    { no: 1, correct: true }, { no: 2, correct: true }, { no: 3, correct: false },
    { no: 4, correct: true }, { no: 5, correct: true }, { no: 6, correct: true }, { no: 7, correct: false }
  ]
}

export const practiceKps = [
  { id: 11, label: '站台门夹人夹物', count: 42 },
  { id: 21, label: '初期火灾扑救', count: 30 },
  { id: 22, label: '疏散引导', count: 25 },
  { id: 31, label: '报告与请示', count: 27 },
  { id: 41, label: '服务用语', count: 19 }
]

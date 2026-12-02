// 题库（M6）模拟数据：question 表字段 q_type、source、review_status、difficulty、kp_id 等，取值见规划文档 9.4、9.5 节。

export const knowledgeTree = [
  {
    id: 1, label: '站台门与车门', children: [
      { id: 11, label: '站台门夹人夹物', count: 46 },
      { id: 12, label: '站台门故障', count: 28 },
      { id: 13, label: '车门故障', count: 21 }
    ]
  },
  {
    id: 2, label: '车站火灾', children: [
      { id: 21, label: '初期火灾扑救', count: 34 },
      { id: 22, label: '疏散引导', count: 29 }
    ]
  },
  {
    id: 3, label: '行车组织', children: [
      { id: 31, label: '报告与请示', count: 31 },
      { id: 32, label: '紧急停车', count: 18 }
    ]
  },
  {
    id: 4, label: '客运服务', children: [
      { id: 41, label: '服务用语', count: 22 },
      { id: 42, label: '大客流组织', count: 17 }
    ]
  },
  {
    id: 5, label: '法规与制度', children: [
      { id: 51, label: '运营管理规定', count: 23 },
      { id: 52, label: '应急演练管理', count: 17 }
    ]
  }
]

export const questionList = [
  { id: '1031', stem: '发现站台门夹人夹物时，站务员首先应采取的措施是（ ）。', qType: 'SINGLE', kp: '站台门夹人夹物', difficulty: 1, source: 'MANUAL', reviewStatus: 'APPROVED', createdBy: '陈立新', updateTime: '2026-10-30 10:21' },
  { id: '1032', stem: '向行调报告站台门夹人夹物时应包含的内容有（ ）。', qType: 'MULTI', kp: '报告与请示', difficulty: 2, source: 'MANUAL', reviewStatus: 'APPROVED', createdBy: '陈立新', updateTime: '2026-10-30 10:26' },
  { id: '1045', stem: '紧急停车按下后，经值班站长同意即可取消紧停。', qType: 'JUDGE', kp: '紧急停车', difficulty: 1, source: 'IMPORT', reviewStatus: 'APPROVED', createdBy: '赵晓燕', updateTime: '2026-10-31 15:02' },
  { id: '1046', stem: '车站初期火灾扑救时，扑救人员应站在（ ）。', qType: 'SINGLE', kp: '初期火灾扑救', difficulty: 1, source: 'IMPORT', reviewStatus: 'APPROVED', createdBy: '赵晓燕', updateTime: '2026-10-31 15:02' },
  { id: '1052', stem: '简述站台门夹人夹物时站务员的处置步骤。', qType: 'SHORT', kp: '站台门夹人夹物', difficulty: 2, source: 'MANUAL', reviewStatus: 'APPROVED', createdBy: '陈立新', updateTime: '2026-11-02 09:40' },
  { id: '1103', stem: '处置站台门夹人夹物期间，安抚乘客的主要方式是（ ）。', qType: 'SINGLE', kp: '站台门夹人夹物', difficulty: 2, source: 'AI', reviewStatus: 'PENDING', createdBy: '陈立新', updateTime: '2026-11-09 09:12' },
  { id: '1104', stem: '取消站台紧急停车前，站务员必须取得（ ）的同意。', qType: 'SINGLE', kp: '站台门夹人夹物', difficulty: 2, source: 'AI', reviewStatus: 'PENDING', createdBy: '陈立新', updateTime: '2026-11-09 09:12' },
  { id: '1098', stem: '组织乘客疏散时，可以引导乘客使用直梯快速撤离。', qType: 'JUDGE', kp: '疏散引导', difficulty: 1, source: 'AI', reviewStatus: 'APPROVED', createdBy: '赵晓燕', updateTime: '2026-11-06 16:35' },
  { id: '1099', stem: '下列关于初期火灾扑救的说法，正确的有（ ）。', qType: 'MULTI', kp: '初期火灾扑救', difficulty: 3, source: 'AI', reviewStatus: 'REJECTED', rejectReason: '答案错误', createdBy: '赵晓燕', updateTime: '2026-11-06 16:41' },
  { id: '1061', stem: '与乘客沟通时，下列用语最恰当的是（ ）。', qType: 'SINGLE', kp: '服务用语', difficulty: 1, source: 'MANUAL', reviewStatus: 'APPROVED', createdBy: '赵晓燕', updateTime: '2026-11-03 11:18' }
]

export const questionStats = { total: 286, approved: 254, pending: 5, rejected: 27, ai: 63 }

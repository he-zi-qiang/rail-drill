// 培训计划与资格证（M2）模拟数据。training_plan 1 与 docs/_约定.md 一致；
// 证书编号 cert_no = 岗位编码 + 发证日期 + 流水号，到期日 = 发证日 + 24 个月；今天按 2026-11-09 计。

export const plans = [
  {
    id: '1', name: '2026 年第四季度站务员上岗培训', postId: 1, enrollStart: '2026-09-28', enrollEnd: '2026-10-12',
    trainStart: '2026-10-13', trainEnd: '2026-11-30', assessScript: '站台门夹人夹物 v1', practiceScript: '车站火灾初期处置 v1',
    status: 'IN_PROGRESS', approved: 3, pending: 0, createBy: '王敏'
  },
  {
    id: '2', name: '2027 年第一季度站务员上岗培训', postId: 1, enrollStart: '2026-11-01', enrollEnd: '2026-11-20',
    trainStart: '2026-12-01', trainEnd: '2027-01-31', assessScript: '站台门夹人夹物 v1', practiceScript: '车站火灾初期处置 v1',
    status: 'ENROLLING', approved: 0, pending: 1, createBy: '王敏'
  },
  {
    id: '3', name: '2027 年第一季度行车值班员复训', postId: 2, enrollStart: '2026-12-01', enrollEnd: '2026-12-15',
    trainStart: '2027-01-04', trainEnd: '2027-02-28', assessScript: '', practiceScript: '',
    status: 'DRAFT', approved: 0, pending: 0, createBy: '王敏', note: '待绑定已发布的行车值班员考核剧本后才能发布报名'
  }
]

export const enrolls = [
  { id: '205', userId: '17', name: '郑浩', dept: '文华路站', postId: 1, planId: '2', planName: '2027 年第一季度站务员上岗培训', applyTime: '2026-11-08 20:14', status: 'PENDING', approver: '', auditTime: '' },
  { id: '104', userId: '17', name: '郑浩', dept: '文华路站', postId: 1, planId: '1', planName: '2026 年第四季度站务员上岗培训', applyTime: '2026-09-29 18:40', status: 'CANCELLED', approver: '', auditTime: '2026-10-10 09:12', remark: '学员本人取消（排班冲突）' },
  { id: '103', userId: '15', name: '周晨', dept: '文华路站', postId: 1, planId: '1', planName: '2026 年第四季度站务员上岗培训', applyTime: '2026-09-29 10:05', status: 'APPROVED', approver: '王敏', auditTime: '2026-10-09 14:22' },
  { id: '102', userId: '14', name: '孙悦', dept: '明德路站', postId: 1, planId: '1', planName: '2026 年第四季度站务员上岗培训', applyTime: '2026-09-28 16:31', status: 'APPROVED', approver: '王敏', auditTime: '2026-10-09 14:21' },
  { id: '101', userId: '11', name: '张伟', dept: '明德路站', postId: 1, planId: '1', planName: '2026 年第四季度站务员上岗培训', applyTime: '2026-09-28 09:16', status: 'APPROVED', approver: '王敏', auditTime: '2026-10-09 14:20' }
]

export const certificates = [
  { id: '9', certNo: 'XCZB-20260318-002', userId: '16', name: '吴倩', dept: '文华路站', deptId: 4, postId: 2, planName: '2026 年第一季度行车值班员培训', examScore: 88, drillScore: 86, issueDate: '2026-03-18', expireDate: '2028-03-18', status: 'VALID' },
  { id: '7', certNo: 'XCZB-20251220-001', userId: '12', name: '李娜', dept: '明德路站', deptId: 3, postId: 2, planName: '2025 年第四季度行车值班员培训', examScore: 82, drillScore: 84, issueDate: '2025-12-20', expireDate: '2027-12-20', status: 'VALID' },
  { id: '4', certNo: 'ZBZZ-20241128-003', userId: '13', name: '王磊', dept: '明德路站', deptId: 3, postId: 3, planName: '2024 年第四季度值班站长培训', examScore: 91, drillScore: 88, issueDate: '2024-11-28', expireDate: '2026-11-28', status: 'EXPIRING' },
  { id: '3', certNo: 'ZBZZ-20241015-001', userId: '18', name: '冯静', dept: '文华路站', deptId: 4, postId: 3, planName: '2024 年第三季度值班站长培训', examScore: 79, drillScore: 83, issueDate: '2024-10-15', expireDate: '2026-10-15', status: 'EXPIRED' },
  { id: '5', certNo: 'ZWY-20250610-004', userId: '15', name: '周晨', dept: '文华路站', deptId: 4, postId: 1, planName: '2025 年第二季度站务员上岗培训', examScore: 76, drillScore: 81, issueDate: '2025-06-10', expireDate: '2027-06-10', status: 'REVOKED', revokeReason: '离岗超过 6 个月，按培训管理制度吊销，须重新参加上岗培训' }
]

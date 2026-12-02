// 用户与权限（M3）模拟数据：部门树与固定编号一致（1 公司 / 2 线路中心 / 3、4 车站），站名均为虚构。

export const deptTree = [
  {
    id: 1, label: '城轨运营有限公司', type: 'COMPANY', children: [
      {
        id: 2, label: '一号线运营中心', type: 'LINE_CENTER', children: [
          { id: 3, label: '明德路站', type: 'STATION' },
          { id: 4, label: '文华路站', type: 'STATION' }
        ]
      }
    ]
  }
]

export const roleList = [
  { id: 1, code: 'ADMIN', name: '系统管理员', dataScope: 'ALL' },
  { id: 2, code: 'TRAIN_ADMIN', name: '培训管理员', dataScope: 'ALL' },
  { id: 3, code: 'INSTRUCTOR', name: '教员', dataScope: 'ALL' },
  { id: 4, code: 'STUDENT', name: '学员', dataScope: 'SELF' },
  { id: 5, code: 'DEPT_LEADER', name: '部门主管', dataScope: 'DEPT' }
]

export const postList = [
  { id: 1, name: '站务员', certValidMonths: 24, examPassScore: 60, drillPassScore: 80 },
  { id: 2, name: '行车值班员', certValidMonths: 24, examPassScore: 60, drillPassScore: 80 },
  { id: 3, name: '值班站长', certValidMonths: 24, examPassScore: 60, drillPassScore: 80 }
]

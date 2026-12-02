// 演示账号：编号与 docs/_约定.md“演示数据固定编号”一致；人员姓名均为虚构。
// 原型阶段不校验密码，演示账号统一密码见仓库 README“演示账号”一节（仅本地演示）。

export const demoUsers = [
  { id: '1', username: 'admin', realName: '系统管理员', deptId: 1, postId: null, roles: ['ADMIN'], status: 1, lastLogin: '2026-11-09 08:12:40' },
  { id: '2', username: 'train01', realName: '王敏', deptId: 1, postId: null, roles: ['TRAIN_ADMIN'], status: 1, lastLogin: '2026-11-09 08:30:05' },
  { id: '3', username: 'teacher01', realName: '陈立新', deptId: 2, postId: null, roles: ['INSTRUCTOR'], status: 1, lastLogin: '2026-11-09 08:45:18' },
  { id: '4', username: 'teacher02', realName: '赵晓燕', deptId: 2, postId: null, roles: ['INSTRUCTOR'], status: 1, lastLogin: '2026-11-08 16:20:33' },
  { id: '5', username: 'leader01', realName: '刘建国', deptId: 3, postId: 3, roles: ['DEPT_LEADER'], status: 1, lastLogin: '2026-11-08 09:02:11', remark: '明德路站站长' },
  { id: '11', username: 'stu01', realName: '张伟', deptId: 3, postId: 1, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-09 09:10:26' },
  { id: '12', username: 'stu02', realName: '李娜', deptId: 3, postId: 2, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-08 19:41:02' },
  { id: '13', username: 'stu03', realName: '王磊', deptId: 3, postId: 3, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-07 10:15:47' },
  { id: '14', username: 'stu04', realName: '孙悦', deptId: 3, postId: 1, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-09 07:58:13' },
  { id: '15', username: 'stu05', realName: '周晨', deptId: 4, postId: 1, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-08 21:03:55' },
  { id: '16', username: 'stu06', realName: '吴倩', deptId: 4, postId: 2, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-06 14:27:30' },
  { id: '17', username: 'stu07', realName: '郑浩', deptId: 4, postId: 1, roles: ['STUDENT'], status: 1, lastLogin: '2026-11-09 09:25:08', lockedUntil: '2026-11-09 09:40:08', failCount: 5 },
  { id: '18', username: 'stu08', realName: '冯静', deptId: 4, postId: 3, roles: ['STUDENT'], status: 0, lastLogin: '2026-10-30 11:12:09' }
]

// 角色切换（原型用）时，每个角色对应的默认演示用户
export const roleDefaultUser = {
  STUDENT: '11',
  INSTRUCTOR: '3',
  TRAIN_ADMIN: '2',
  ADMIN: '1',
  DEPT_LEADER: '5'
}

export function findUser(idOrName) {
  return demoUsers.find((u) => u.id === String(idOrName) || u.username === idOrName)
}

// 字典与状态值：编码与规划文档第 9.5 节、sys_dict 保持一致，只追加不改名。

export const ROLES = {
  STUDENT: { label: '学员', tag: 'success' },
  INSTRUCTOR: { label: '教员', tag: 'primary' },
  TRAIN_ADMIN: { label: '培训管理员', tag: 'warning' },
  ADMIN: { label: '系统管理员', tag: 'danger' },
  DEPT_LEADER: { label: '部门主管', tag: 'info' }
}
export const ROLE_ORDER = ['STUDENT', 'INSTRUCTOR', 'TRAIN_ADMIN', 'ADMIN', 'DEPT_LEADER']

export const POSTS = { 1: '站务员', 2: '行车值班员', 3: '值班站长' }

export const DEPTS = {
  1: '城轨运营有限公司',
  2: '一号线运营中心',
  3: '明德路站',
  4: '文华路站'
}

export const Q_TYPES = {
  SINGLE: { label: '单选', tag: 'primary' },
  MULTI: { label: '多选', tag: 'success' },
  JUDGE: { label: '判断', tag: 'warning' },
  SHORT: { label: '简答', tag: 'info' }
}

export const Q_SOURCES = {
  MANUAL: { label: 'MANUAL', text: '人工录入', tag: 'info' },
  IMPORT: { label: 'IMPORT', text: 'Excel 导入', tag: 'primary' },
  AI: { label: 'AI', text: 'AI 生成', tag: 'warning' }
}

export const REVIEW_STATUS = {
  PENDING: { label: '待审核', tag: 'warning' },
  APPROVED: { label: '已通过', tag: 'success' },
  REJECTED: { label: '已驳回', tag: 'danger' }
}

export const REJECT_REASONS = ['超纲', '答案错误', '表述不清', '重复']

export const CERT_STATUS = {
  VALID: { label: '有效', tag: 'success' },
  EXPIRING: { label: '即将到期', tag: 'warning' },
  EXPIRED: { label: '已过期', tag: 'info' },
  REVOKED: { label: '已吊销', tag: 'danger' }
}

export const PLAN_STATUS = {
  DRAFT: { label: '草稿', tag: 'info' },
  ENROLLING: { label: '报名中', tag: 'primary' },
  IN_PROGRESS: { label: '进行中', tag: 'success' },
  FINISHED: { label: '已结束', tag: 'info' }
}

export const ENROLL_STATUS = {
  PENDING: { label: '待审批', tag: 'warning' },
  APPROVED: { label: '已通过', tag: 'success' },
  REJECTED: { label: '已驳回', tag: 'danger' },
  CANCELLED: { label: '已取消', tag: 'info' }
}

export const DRILL_PURPOSE = {
  PRACTICE: { label: '练习', tag: 'success' },
  ASSESS: { label: '考核', tag: 'danger' }
}

export const DRILL_MODE = {
  AI: { label: 'AI 模式', tag: 'primary' },
  TREE: { label: '剧情树模式', tag: 'warning' }
}

export const DRILL_STATUS = {
  RUNNING: { label: '进行中', tag: 'primary' },
  SCORING: { label: '评分中', tag: 'warning' },
  SCORED: { label: '已评分', tag: 'success' },
  CONFIRMED: { label: '已确认', tag: 'success' },
  ABORTED: { label: '已中止', tag: 'info' }
}

export const DIMENSIONS = {
  SAFETY: '安全确认',
  REPORT: '上报流程',
  TIMELINESS: '处置时效',
  COMMUNICATION: '沟通用语'
}

export const AI_ROLES = {
  PASSENGER: 'AI 乘客',
  DISPATCHER: 'AI 行车调度员'
}

export const SCENE_CODES = {
  DRILL_ACTION: '演练动作识别',
  DRILL_ROLE: '演练角色台词',
  DRILL_SCORE: '演练评分官',
  KB_QA: '规章问答',
  QGEN: '智能出题',
  GRADE_SUBJ: '主观题初评',
  EMBED: '向量化'
}

export const AI_LOG_STATUS = {
  SUCCESS: { label: 'SUCCESS', tag: 'success' },
  FALLBACK: { label: 'FALLBACK', tag: 'warning' },
  FAILED: { label: 'FAILED', tag: 'danger' }
}

export const PARSE_STATUS = {
  PENDING: { label: '待解析', tag: 'info' },
  PARSING: { label: '解析中', tag: 'warning' },
  DONE: { label: '已完成', tag: 'success' },
  FAILED: { label: '失败', tag: 'danger' }
}

export const USER_STATUS = {
  ENABLED: { label: '正常', tag: 'success' },
  DISABLED: { label: '停用', tag: 'info' },
  LOCKED: { label: '已锁定', tag: 'danger' }
}

export function tagOf(dict, code) {
  return (dict[code] && dict[code].tag) || 'info'
}
export function labelOf(dict, code) {
  return (dict[code] && dict[code].label) || code
}

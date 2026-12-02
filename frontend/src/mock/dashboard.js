// 工作台：按角色给出统计卡片、待办与趋势图数据（教学模拟数据，日期以 2026-11-09 为“今天”）

export const dashboard = {
  STUDENT: {
    cards: [
      { label: '练习演练', value: 6, unit: '次', sub: '本月累计 · 不限次数', icon: 'VideoPlay', color: '#1f5fbf' },
      { label: '最近演练得分', value: 85, unit: '分', sub: '站台门夹人夹物 · 及格线 80', icon: 'TrendCharts', color: '#16a34a' },
      { label: '考核剩余次数', value: 1, unit: '次', sub: '每计划最多 2 次，已用 1 次', icon: 'Flag', color: '#d97706' },
      { label: '规章问答', value: 14, unit: '次', sub: '本周提问', icon: 'ChatDotRound', color: '#7c3aed' }
    ],
    todos: [
      { type: '考试', level: 'danger', title: '2026 年第四季度站务员上岗培训 · 理论考试', desc: '11-12 09:00～11:00，限时 60 分钟，切屏超过 3 次强制交卷', action: '进入考试', to: '/exam/answer/3001' },
      { type: '考核演练', level: 'warning', title: '站台门夹人夹物 · 考核第 1 次待教员确认', desc: '记录 1846 总分 76，低于及格线 80；本计划剩余 1 次，须以 AI 模式开始', action: '看报告', to: '/drill/report/1846' },
      { type: '演练', level: 'primary', title: '站台门夹人夹物 · 练习进行中', desc: '记录 1852 已进行 5 轮，30 分钟无操作将自动中止', action: '继续', to: '/drill/run/1852' },
      { type: '报名', level: 'success', title: '报名“2026 年第四季度站务员上岗培训”已通过', desc: '审批人 王敏 · 2026-10-09 14:20', action: '查看', to: '/dashboard' }
    ],
    trend: {
      title: '近 6 次练习演练得分',
      x: ['10-21', '10-24', '10-28', '10-31', '11-04', '11-07'],
      series: [{ name: '总分', data: [62, 68, 71, 76, 79, 85] }],
      markLine: 80
    },
    notices: [
      '本系统属桌面推演，不计入实战演练次数和比例。',
      '站名“明德路站”与《车站应急处置预案（教学模拟）》均为教学模拟数据。',
      '理论考试及格且考核演练经教员确认并达到 80 分，方可获得上岗资格证。'
    ]
  },
  INSTRUCTOR: {
    cards: [
      { label: '待审核 AI 题', value: 5, unit: '道', sub: '审核通过后才可组卷', icon: 'MagicStick', color: '#d97706' },
      { label: '待确认考核演练', value: 3, unit: '条', sub: '确认或改分后计入评定', icon: 'Stamp', color: '#dc2626' },
      { label: '待复核简答题', value: 12, unit: '份', sub: 'AI 初评已完成 9 份', icon: 'EditPen', color: '#1f5fbf' },
      { label: '题库题目', value: 286, unit: '道', sub: 'APPROVED 254 道', icon: 'Files', color: '#16a34a' }
    ],
    todos: [
      { type: '出题审核', level: 'warning', title: '出题任务 #36 已完成：站台门夹人夹物 · 单选 5 道', desc: '程序校验全部通过，1 道标记“疑似重复”', action: '去审核', to: '/qgen/review' },
      { type: '演练确认', level: 'danger', title: '张伟 · 站台门夹人夹物（考核第 1 次）', desc: '记录 1846：规则分 58，AI 分 20，额外扣分 2，总分 76', action: '去确认', to: '/drill/report/1846' },
      { type: '知识库', level: 'primary', title: '《车站应急处置预案（教学模拟）》解析完成', desc: '共 42 个条款切片，待标注场景标签 6 条', action: '去标注', to: '/kb/documents' },
      { type: '阅卷', level: 'success', title: '理论考试（第四季度站务员）简答题复核', desc: '12 份待复核，AI 与规则估分差异较大的 2 份已标红', action: '去复核', to: '/dashboard' }
    ],
    trend: {
      title: '近 7 天 AI 出题审核情况',
      x: ['11-03', '11-04', '11-05', '11-06', '11-07', '11-08', '11-09'],
      series: [
        { name: '通过', data: [6, 8, 4, 9, 7, 3, 2] },
        { name: '驳回', data: [2, 1, 2, 3, 1, 1, 0] }
      ],
      bar: true
    },
    notices: ['AI 生成的题目须逐题审核，驳回须选择原因。', '考核演练成绩经确认后才进入资格评定，改分须填写理由。']
  },
  TRAIN_ADMIN: {
    cards: [
      { label: '进行中计划', value: 1, unit: '个', sub: '报名中 1 个 · 草稿 1 个', icon: 'Calendar', color: '#1f5fbf' },
      { label: '待审批报名', value: 1, unit: '人', sub: '2027 年第一季度站务员上岗培训', icon: 'Stamp', color: '#d97706' },
      { label: '有效证书', value: 2, unit: '本', sub: '另有即将到期 1 本', icon: 'Medal', color: '#16a34a' },
      { label: '即将到期证书', value: 1, unit: '本', sub: '30 天内到期，已发提醒', icon: 'Warning', color: '#dc2626' }
    ],
    todos: [
      { type: '报名审批', level: 'warning', title: '2027 年第一季度站务员上岗培训：1 人待审批', desc: '郑浩（文华路站）11-08 提交，报名截止 11-20', action: '去审批', to: '/cert/plans' },
      { type: '资格评定', level: 'primary', title: '2026 年第四季度站务员上岗培训可开始评定', desc: '报名通过 3 人；理论成绩发布、考核演练确认后可评定', action: '去评定', to: '/cert/certificates' },
      { type: '证书到期', level: 'danger', title: '王磊（值班站长）证书将于 2026-11-28 到期', desc: '系统已发送站内消息，建议安排复训', action: '查看', to: '/cert/certificates' }
    ],
    trend: {
      title: '证书状态分布',
      x: ['有效', '即将到期', '已过期', '已吊销'],
      series: [{ name: '证书数', data: [2, 1, 1, 1] }],
      bar: true
    },
    notices: ['资格评定逐人独立事务，单人失败不影响他人。', '证书到期前 30 天自动置为“即将到期”并发送提醒。']
  },
  ADMIN: {
    cards: [
      { label: '用户总数', value: 13, unit: '人', sub: '学员 8 · 教员 2 · 管理 3', icon: 'User', color: '#1f5fbf' },
      { label: '今日 AI 调用', value: 428, unit: '次', sub: '成功率 98.6%', icon: 'Cpu', color: '#16a34a' },
      { label: 'FALLBACK 次数', value: 6, unit: '次', sub: '已切换百炼备用', icon: 'Switch', color: '#d97706' },
      { label: '锁定账号', value: 1, unit: '个', sub: '连续失败 5 次锁 15 分钟', icon: 'Lock', color: '#dc2626' }
    ],
    todos: [
      { type: '账号', level: 'danger', title: 'stu07（郑浩）连续 5 次密码错误已锁定', desc: '09:40 自动解锁，可在用户管理中重置密码', action: '去处理', to: '/system/users' },
      { type: '网关', level: 'warning', title: 'DRILL_ROLE 今日 FALLBACK 4 次', desc: '主模型 deepseek-flash 首字超时，已切 qwen-plus', action: '看日志', to: '/ai/logs' },
      { type: '配置', level: 'primary', title: '故障演示开关当前均为关闭', desc: '答辩演示前请确认开关状态', action: '查看', to: '/ai/logs' }
    ],
    trend: {
      title: '今日各场景 AI 调用次数',
      x: ['DRILL_ACTION', 'DRILL_ROLE', 'DRILL_SCORE', 'KB_QA', 'QGEN', 'GRADE_SUBJ', 'EMBED'],
      series: [{ name: '调用次数', data: [126, 118, 9, 87, 6, 22, 60] }],
      bar: true
    },
    notices: ['API Key 仅由环境变量注入，前端与仓库中不出现任何 Key。', '故障演示开关只用于演示与测试，操作会记入操作日志。']
  },
  DEPT_LEADER: {
    cards: [
      { label: '本站学员', value: 4, unit: '人', sub: '明德路站', icon: 'User', color: '#1f5fbf' },
      { label: '本站证书', value: 2, unit: '本', sub: '有效 1 · 即将到期 1', icon: 'Medal', color: '#16a34a' },
      { label: '待确认考核演练', value: 1, unit: '条', sub: '张伟 · 76 分', icon: 'TrendCharts', color: '#7c3aed' },
      { label: '本站在训学员', value: 2, unit: '人', sub: '张伟、孙悦', icon: 'Reading', color: '#d97706' }
    ],
    todos: [
      { type: '证书', level: 'warning', title: '王磊（值班站长）证书将于 11-28 到期', desc: '建议安排报名 2027 年第一季度复训', action: '查看', to: '/cert/certificates' },
      { type: '培训', level: 'primary', title: '2026 年第四季度站务员上岗培训进行中', desc: '本站报名通过 2 人：张伟、孙悦', action: '查看', to: '/cert/plans' }
    ],
    trend: {
      title: '本站学员练习演练最高分',
      x: ['张伟', '李娜', '王磊', '孙悦'],
      series: [{ name: '最高分', data: [85, 84, 88, 78] }],
      bar: true,
      markLine: 80
    },
    notices: ['部门主管只读本部门及下级车站的成绩与证书。']
  }
}

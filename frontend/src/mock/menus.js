// 模拟登录后后端按 sys_role_menu 返回的菜单（原型阶段前端写死）。
// 路由与规划文档 8.3 节“前端页面清单”一致；一名用户兼有多个角色时菜单取并集（见 4.1 节）。

export const roleMenus = {
  STUDENT: [
    {
      title: '工作台',
      path: '/dashboard',
      icon: 'Odometer'
    },
    {
      group: '情景演练',
      items: [
        {
          title: '演练中心',
          path: '/drill/hall',
          icon: 'VideoPlay'
        }
      ]
    },
    {
      group: '理论学习',
      items: [
        {
          title: '我的考试',
          path: '/practice',
          icon: 'Timer'
        },
        {
          title: '规章问答',
          path: '/kb/qa',
          icon: 'ChatDotRound'
        },
        {
          title: '题库练习',
          path: '/practice/drill-questions',
          icon: 'EditPen'
        },
        {
          title: '错题本',
          path: '/practice/wrong-book',
          icon: 'Notebook'
        }
      ]
    },
    {
      group: '培训与证书',
      items: [
        {
          title: '培训报名',
          path: '/cert/enroll',
          icon: 'Calendar'
        },
        {
          title: '我的证书',
          path: '/cert/certificates',
          icon: 'Medal'
        }
      ]
    }
  ],
  INSTRUCTOR: [
    {
      title: '工作台',
      path: '/dashboard',
      icon: 'Odometer'
    },
    {
      group: '题库与出题',
      items: [
        {
          title: '题库管理',
          path: '/question/bank',
          icon: 'Files'
        },
        {
          title: 'AI 出题审核',
          path: '/qgen/review',
          icon: 'MagicStick'
        },
        {
          title: '考试与阅卷',
          path: '/exam/manage',
          icon: 'Timer'
        },
        {
          title: '试卷管理',
          path: '/question/papers',
          icon: 'Tickets'
        },
        {
          title: '考试成绩统计',
          path: '/stats/exam',
          icon: 'Histogram'
        }
      ]
    },
    {
      group: '规章知识库',
      items: [
        {
          title: '知识库文档',
          path: '/kb/documents',
          icon: 'Document'
        },
        {
          title: '规章问答',
          path: '/kb/qa',
          icon: 'ChatDotRound'
        },
        {
          title: '问答统计',
          path: '/stats/kb',
          icon: 'DataLine'
        }
      ]
    },
    {
      group: '情景演练',
      items: [
        {
          title: '剧本管理',
          path: '/drill/scripts',
          icon: 'VideoPlay'
        },
        {
          title: '演练成绩与确认',
          path: '/drill/records',
          icon: 'DataAnalysis'
        }
      ]
    }
  ],
  TRAIN_ADMIN: [
    {
      title: '工作台',
      path: '/dashboard',
      icon: 'Odometer'
    },
    {
      group: '培训管理',
      items: [
        {
          title: '培训计划与报名审批',
          path: '/cert/plans',
          icon: 'Calendar'
        },
        {
          title: '资格证管理',
          path: '/cert/certificates',
          icon: 'Medal'
        }
      ]
    },
    {
      group: '成绩查看',
      items: [
        {
          title: '演练成绩',
          path: '/drill/records',
          icon: 'DataAnalysis'
        },
        {
          title: '考试成绩统计',
          path: '/stats/exam',
          icon: 'Histogram'
        }
      ]
    }
  ],
  ADMIN: [
    {
      title: '工作台',
      path: '/dashboard',
      icon: 'Odometer'
    },
    {
      group: '系统管理',
      items: [
        {
          title: '用户管理',
          path: '/system/users',
          icon: 'User'
        },
        {
          title: '角色与权限',
          path: '/system/roles',
          icon: 'Lock'
        },
        {
          title: '部门与岗位',
          path: '/system/depts',
          icon: 'OfficeBuilding'
        },
        {
          title: '操作日志',
          path: '/system/oper-logs',
          icon: 'Tickets'
        }
      ]
    },
    {
      group: 'AI 网关',
      items: [
        {
          title: 'AI 调用日志与故障开关',
          path: '/ai/logs',
          icon: 'Cpu'
        },
        {
          title: '规章问答统计',
          path: '/stats/kb',
          icon: 'DataLine'
        }
      ]
    }
  ],
  DEPT_LEADER: [
    {
      title: '工作台',
      path: '/dashboard',
      icon: 'Odometer'
    },
    {
      group: '本部门（只读）',
      items: [
        {
          title: '培训计划与报名',
          path: '/cert/plans',
          icon: 'Calendar'
        },
        {
          title: '资格证书',
          path: '/cert/certificates',
          icon: 'Medal'
        },
        {
          title: '演练成绩',
          path: '/drill/records',
          icon: 'DataAnalysis'
        },
        {
          title: '考试成绩统计',
          path: '/stats/exam',
          icon: 'Histogram'
        }
      ]
    }
  ]
}

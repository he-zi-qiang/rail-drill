# 城轨应急演练考核系统（rail-drill）V1.0

《软件工程系统实训》项目。小组：何梓强（组长，M1 AI 情景演练、M2 培训计划与资格证）、李奇航（M3 用户与权限、M4 规章知识库问答、M5 AI 智能出题）、刘冠泽（M6 题库与组卷、M7 在线考试与阅卷、M8 AI 调用网关）。

## 目录

| 路径 | 内容 |
|---|---|
| `backend/` | Spring Boot 3.5.16（JDK 21 目标）+ MyBatis-Plus，8 个模块：`drill` `cert` `system` `kb` `qgen` `question` `exam` `ai`，公共包 `common` |
| `frontend/` | Vue 3 + Vite + Element Plus，学员端、教员端、培训管理端、系统管理端 |
| `sql/schema.sql`、`sql/seed.sql` | 39 张表建表脚本（MySQL 8.4）与演示数据（第 15 周新增 practice_record、wrong_book、wrong_book_exam_sync、kb_qa_log） |
| `scripts/` | `dev-db.sh` 开发库；`run-backend.sh` 启动后端；`test-all.sh` 一键回归，`e2e_*.py` 端到端测试；`eval_ai.py` 真实模型评估；`mock_llm.py` 本地模拟大模型（仅测试用） |
| `docs/` | 规划、需求规格、概要设计、接口详细设计、界面截图、测试记录（`test/`） |
| `docs/diagrams/` | 22 张 UML 与设计图（含第三章 7 张实体属性图）：`drawio/` 为其中 21 张的 draw.io 源文件（可用 draw.io 打开修改），同名 PNG 供文档引用；`5-刘冠泽-1-考试交卷复核发布流程.png` 只有 PNG |

## 运行

```bash
scripts/dev-db.sh start && scripts/dev-db.sh init          # 开发库：本机 MariaDB/MySQL，端口 3407，数据在 .devdb/
cp .env.example .env.local && chmod 600 .env.local         # 可选；填入自己的 DeepSeek / 百炼 Key，该文件已被忽略，不要提交；不配置时 AI 功能按设计降级
cd backend && mvn -DskipTests package && cd .. && scripts/run-backend.sh   # 自动读取 .env.local、选用 JDK 21+，日志在 backend.log
cd frontend && npm install && npm run dev                   # http://localhost:5173
```

部署到 MySQL 8.4 时设置 `DB_HOST`、`DB_PORT`、`DB_USER`、`DB_PASSWORD`，并使用含 `WITH PARSER ngram` 的原始 `schema.sql`。

## 演示账号（仅本地演示数据）

演示密码统一为 `Rail@2026`（启动时写入 BCrypt 值，可用环境变量 `DEMO_PASSWORD` 修改）。

| 角色 | 账号 |
|---|---|
| 系统管理员 | admin |
| 培训管理员 | train01 |
| 教员 | teacher01、teacher02 |
| 部门主管（明德路站） | leader01 |
| 学员 | stu01～stu08 |

开发模式下可用 `#/drill/hall?role=STUDENT` 这类地址直接以该角色的演示账号登录（生产构建不启用）。

## 第 15 周新增功能

| 模块 | 功能 | 页面 |
|---|---|---|
| M3 | 角色与权限（数据范围、启停、菜单分配；停用角色或用户后已登录令牌立即失效）、部门与岗位、操作日志（记录写操作，密码参数不入库） | 系统管理员：角色与权限、部门与岗位、操作日志 |
| M7 | 考试成绩统计（分数段、每题正确率、按车站汇总；部门主管只看本部门）、补考（成绩发布后对不及格和缺考者发起，防重复） | 教员/培训管理员/部门主管：考试成绩统计；考试与阅卷“发起补考” |
| M6 | 试卷管理（手工组卷、随机组卷、查看题目）；题库练习与错题本（即时判分，考试错题自动汇入，连续答对 2 次视为掌握；考试进行中本场试卷题目不可练习） | 教员：试卷管理；学员：题库练习、错题本 |
| M4 | 问答命中率统计（命中率、拒答率、好评率、热门条款、未命中问题）与问答反馈 | 教员/系统管理员：问答统计；规章问答“有用/没用” |
| M5 | AI 题“修改后通过”，采纳率区分直接通过与修改后通过 | 教员：AI 出题审核 |

## AI 与降级

所有大模型调用经 `ai` 包的网关：DeepSeek `deepseek-flash` 为主（关闭思考模式），百炼 `qwen-plus` / `qwen-flash` 为备；超时、熔断（连续 3 次失败停用 60 秒）、每用户每场景每分钟 20 次限流、调用日志。系统管理员可在“AI 调用日志与故障开关”页打开“模拟主模型故障 / 模拟全部故障”。

| 场景 | 模型不可用时 |
|---|---|
| 演练动作识别 | 关键词识别（过滤否定句） |
| 演练角色台词 | 切换剧情树选项模式；考核记为练习、不占次数 |
| 演练评分官 | AI 沟通分“待补”，由教员给分后确认 |
| 规章问答 | 直接展示检索到的条款原文；无依据时拒答且不调用模型 |
| AI 出题 | 任务失败，可重试或手工录题 |
| 简答题初评 | 按关键词覆盖率估分，教员复核 |

## 测试

```bash
scripts/test-all.sh                         # 一键回归：打包+单元测试 21 个+五套端到端测试（每套前重置开发库），结束后以真实密钥重启后端
cd backend && mvn test                      # 单元测试 21 个
python3 scripts/e2e_m1m2.py                 # 演练与资格证主流程 27 项（无 Key，走降级路径）
python3 scripts/e2e_m6m7.py                 # 题库组卷与考试阅卷 17 项
python3 scripts/e2e_step3.py                # 第 15 周新增功能与审查问题回归 61 项
# 以下两套使用本地模拟模型：先 python3 scripts/mock_llm.py，后端以 DEEPSEEK_BASE_URL=http://127.0.0.1:9099 DEEPSEEK_API_KEY=test
#   DASHSCOPE_BASE_URL=http://127.0.0.1:9099 DASHSCOPE_API_KEY=test 启动，再运行：
python3 scripts/e2e_ai.py                   # AI 链路 9 项
python3 scripts/e2e_module.py               # M1、M2 按功能逐项测试 92 项，结果写入 docs/test/M1M2-模块测试记录.md
# 真实模型评估（约 280 次 DeepSeek 调用，用 docs/test/动作识别测试集.json 的 60 句话术）：
scripts/run-backend.sh && python3 scripts/eval_ai.py docs/test/AI专项评估结果.json
```

每次运行端到端测试前先 `scripts/dev-db.sh init` 重置数据（先删库：`mysql -uroot -S /tmp/rail-drill-devdb.sock -e "drop database rail_drill"`）。

## 与设计的差异

| 设计 | 当前实现 | 说明 |
|---|---|---|
| Redis（会话、幂等、计时、限流） | 应用内存 + 数据库扫描 | 开发机无 Redis；单实例运行，重启后演练进度从数据库恢复 |
| Sa-Token | 自研令牌（12 小时）+ `@RequireRole` 注解 | 功能等价，多实例部署时令牌需改存 Redis |
| Spring AI | JDK HttpClient 直连 OpenAI 兼容接口 | 便于精确控制超时、重试与关闭思考模式 |
| 向量检索（text-embedding-v4） | 两路关键词检索经 RRF 融合 | V1.0 没有向量化和向量检索代码，`kb_chunk` 只保留了 `embedding` 列；接入需新增这部分代码 |
| 流式输出 | SSE 分片推送完整回复 | 未使用模型的逐 token 流 |
| Docker Compose + Nginx 部署 | 本机脚本启动（`scripts/run-backend.sh` + Vite 开发服务器） | 仓库只有后端 `backend/Dockerfile`，没有 compose 文件和 Nginx 配置 |
| 菜单由后端按角色下发 | 后端已提供 `/api/system/my-menus`，前端仍用 `mock/menus.js` | 两者内容一致；切换只需改登录后的菜单来源 |
| 操作日志记录全部写请求 | 未登录或无权限被直接拒绝的请求不记录 | 鉴权拦截器先于日志拦截器执行 |

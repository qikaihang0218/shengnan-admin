# 胜楠管理平台（shengnan-admin）

一个**独立实现**的企业级权限管理系统，前后端分离架构。包含用户认证、RBAC 权限、数据权限、文件管理、审计日志、可视化定时任务、全员通知与多主题切换。

> 本项目为独立设计实现，采用自有数据模型（`sp_` 前缀）、字段约定与权限模型，不依赖任何第三方后台框架源码。
>
> 仓库地址：https://github.com/qikaihang0218/shengnan-admin.git

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 8 · Spring Boot 2.7 · Spring Security · JWT · MyBatis-Plus 3.5 · Janino |
| 前端 | Vue 3 · Vite 5 · Element Plus · Pinia · Vue Router 4 · Axios |
| 数据库 | MySQL 5.7+（utf8mb4） |

## 功能特性

- ✅ **认证**：账号密码登录 + 图形验证码 + JWT（HttpOnly Cookie 承载）+ 令牌黑名单（登出即失效）
- ✅ **动态路由**：后端按角色权限生成菜单，刷新后从用户信息恢复
- ✅ **按钮级权限**：`@PreAuthorize` + 前端 `hasPerm()` 双重控制
- ✅ **数据权限**：全部 / 本部门 / 本部门及以下 / 仅本人
- ✅ **账号管理**：增删改查、启停、重置密码、分配角色与部门
- ✅ **角色管理**：权限树勾选分配、数据范围配置
- ✅ **权限资源**：目录/菜单/动作三级树形维护
- ✅ **部门 / 岗位 / 字典 / 系统参数**：完整维护界面
- ✅ **登录记录 / 操作日志**：审计追踪 + 清空
- ✅ **文件管理**：上传、在线预览、下载、删除
- ✅ **定时任务**：可视化调度，三种类型（Java 方法 / Shell 脚本 / Java 代码），Spring Task 动态注册
- ✅ **全员通知**：管理员发布通知/公告，全体账号通过顶部铃铛查看，未读角标 + 已读记录；内容支持安全的 Markdown 渲染（HTML/脚本自动过滤）
- ✅ **在线考试**：题库维护、手动组卷、按部门/人员指定参考范围、限时作答、交卷自动判分、逐题解析、成绩统计报表
- ✅ **多主题**：5 套主题（4 浅色主色 + 1 深色模式），顶栏一键切换，本地持久化

## 快速启动

```bash
# 1. 初始化数据库（创建 shengnan_platform）
mysql -uroot -p < backend/src/main/resources/sql/init.sql

# 2. 启动后端（端口 8081）
cd backend && mvn clean package -DskipTests && java -jar target/shengnan-admin-1.0.0.jar

# 3. 启动前端（端口 5174）
cd frontend && npm install && npm run dev
```

浏览器打开 `http://localhost:5174`，默认账号 `admin` / `admin123`。

### 环境变量（可选，生产必配）

数据库账号密码与 JWT 密钥支持环境变量覆盖，未设置时使用内置默认值（便于本地开发）：

| 变量名 | 默认值 | 说明 |
|---|---|---|
| `SP_DB_USERNAME` | `root` | 数据库账号 |
| `SP_DB_PASSWORD` | `admin` | 数据库密码（生产务必修改） |
| `SP_JWT_SECRET` | 配置文件内的示例值 | JWT 签名密钥（生产务必改成随机长字符串） |

```bash
# Linux / macOS
export SP_DB_PASSWORD='你的数据库密码'
export SP_JWT_SECRET='一串足够长的随机字符串'

# Windows PowerShell
$env:SP_DB_PASSWORD='你的数据库密码'
$env:SP_JWT_SECRET='一串足够长的随机字符串'
```

### 已安装实例升级（新增全员通知）

如果数据库是旧版初始化的（没有通知相关表），执行增量脚本即可（可重复执行）：

```bash
mysql -uroot -p < backend/src/main/resources/sql/notice.sql
```

该脚本会创建 `sp_notice` / `sp_notice_read` 两张表，并补充通知菜单与 `notice:*` 权限。全新安装无需执行，`init.sql` 已内置。

### 已安装实例升级（新增在线考试）

考试模块的建表脚本 `backend/src/main/resources/sql/exam.sql` 属于**手动执行**的增量脚本（`init.sql` 未包含），全新安装和旧库升级都需执行一次：

```bash
# 注意必须指定 utf8mb4，否则脚本内的中文会写成字面 ?
mysql -uroot -p --default-character-set=utf8mb4 shengnan_platform < backend/src/main/resources/sql/exam.sql
```

执行后得到 5 张 `sp_exam_*` 表、考试菜单与 `exam:*` 权限，并预置 8 道演示题与 1 份已发布试卷。

如果之前误用 GBK 连接执行导致中文变成 `?`，或成绩相关权限标识缺失，把仓库根目录的 `sql/V2__exam_fix.sql` 放进 `./sql` 目录并重启后端即可自动回填（该脚本已在 `sp_sql_migration` 中登记，幂等且不会重复执行）。

## 模块图文说明

### 在线考试

从出题、组卷、发布到考生作答、自动判分、成绩统计的完整闭环，共 4 个页面、5 张表。

![考试管理菜单](docs/images/exam-question.png)

#### 1. 题库管理（`/exam/question`）

- **四种题型**：单选、多选、判断、填空。选择/判断题需逐个填写「选项键 + 选项内容」，可增删选项。
- **答案格式**：单选填 `A`；多选填 `ABD`（顺序无关，自动归一化）；判断填 `T`/`F`（也接受「正确/错误/对/错/是/否/true/false/1/0」）；填空**多空用 `||` 分隔，同一空的同义答案用 `/` 分隔**，例如 `北京||上海/沪`。
- **筛选维度**：题型、难度（简单/中等/困难）、科目（来自字典 `sys_exam_category`）、启用状态、题干关键字。
- **停用不等于删除**：停用的题目不再出现在组卷列表，但已发布试卷的历史成绩不受影响（答案与分值在开考时已快照）。
- 权限：`exam:question:list / create / update / delete`

![试卷管理](docs/images/exam-paper.png)

#### 2. 试卷管理（`/exam/paper`）

- **基本信息**：试卷名称、科目、及格分、时长（分钟）、允许考试次数、考试窗口（起止时间）、试卷说明。
- **选题组卷**：弹窗内按题型/科目/关键字筛选题库，勾选加入试卷；总分由所选分值自动累加，及格分不得大于总分。
- **参考范围**：可指定**部门**（含该部门全部子部门）或**具体人员**，多目标取并集。未指定范围无法发布。
- **三种状态流转**：
  - `草稿` → 「保存并发布」绑定参考范围后立即生效，考生端可见；
  - `已发布` → 「撤回」回到草稿，考生端立即隐藏，已产生的成绩保留；
  - `已发布` → 「结束」进入不可作答状态，用于封卷归档。
- **删除限制**：已发布的试卷须先撤回；已有考试记录的试卷不可删除。
- 权限：`exam:paper:list / create / update / delete / publish`

![考生作答界面](docs/images/exam-taking.png)

#### 3. 我的考试（`/exam/my`）

考生视角，权限仅需 `exam:take`，普通账号即可作答。

![我的考试列表](docs/images/exam-my.png)

- 列表展示「未开始 / 进行中 / 已交卷 / 次数已用完」以及每次考试的成绩与是否通过。
- **开始考试**即生成一条答卷记录，同时按试卷题目快照出逐题记录（题干、题型、分值、正确答案全部落库，题库后续修改不影响历史成绩）。
- **倒计时**取自服务端 `expireTime`，前端倒计时归零自动交卷；`已答 n / 总题数` 实时统计。
- **暂存**可中途保存答案，关掉浏览器再回来继续作答（仍是同一次作答，不消耗次数）。
- **答题格式**：填空多空用 `||` 分隔，与题库约定一致。
- **交卷后立即自动判分**并展示得分、通过与否及逐题解析。
- 次数控制：已交卷次数达到「允许次数」后按钮消失，服务端二次校验，重复交卷会被拒绝。

![交卷后的成绩解析](docs/images/exam-result.png)

#### 4. 成绩记录（`/exam/record`）

管理员视角，页面内两个 Tab。

- **成绩记录**：按考试、状态、是否通过、考生姓名/账号筛选；列出次数、得分/总分、正确率、用时、交卷方式（手动 / 超时自动）。
  - **解析**抽屉逐题还原：考生答案、正确答案、本题得分、答案解析，正确项绿色高亮，含完整考试元信息（部门、第几次、开始/交卷时间、用时、交卷方式）。
- **统计报表**：可选定单份试卷或统计全部已交卷记录，输出交卷人次、参考人数、平均分、最高分、最低分、通过率、分数段分布（60 以下 / 60-69 / … / 90 以上条形图）与**每题答对率**（识别讲错率高的题目，答对率 100% 的行带对勾标记）。

![成绩记录列表](docs/images/exam-record.png)
![逐题解析抽屉](docs/images/exam-detail.png)
- 判分规则：单选/判断全对得分；多选须与正确答案完全一致，错选多选均不得分；填空逐空比对，命中任一同义答案即视为该空正确，所有空正确才得分。
- 权限：`exam:record:list`（列表与解析）、`exam:record:stat`（统计报表）、`exam:record:delete`（删除成绩）

![成绩统计报表](docs/images/exam-stat.png)

#### 接口一览

| 前缀 | 方法 | 说明 |
|---|---|---|
| `/api/exam/question` | `GET /list`、`GET /{id}`、`POST`、`PUT`、`DELETE /{id}` | 题库增删改查 |
| `/api/exam/paper` | `GET /list`、`GET /options`、`GET /{id}`、`POST`、`PUT`、`DELETE /{id}` | 试卷维护 |
| `/api/exam/paper` | `POST /{id}/publish`、`/{id}/revoke`、`/{id}/finish` | 发布 / 撤回 / 结束 |
| `/api/exam/take` | `GET /list`、`GET /categories`、`GET /records`、`GET /records/{id}` | 考生侧查询 |
| `/api/exam/take` | `POST /{paperId}/start`、`/{recordId}/save`、`/{recordId}/submit` | 开考 / 暂存 / 交卷 |
| `/api/exam/record` | `GET /list`、`GET /stat`、`GET /{id}`、`DELETE /{id}` | 成绩与统计 |

#### 数据表

| 表名 | 作用 |
|---|---|
| `sp_exam_question` | 题库：题干、题型、选项 JSON、答案、解析、分值、难度、科目 |
| `sp_exam_paper` | 试卷：总分、及格分、时长、允许次数、考试窗口、题目 ID 与逐题分值、状态 |
| `sp_exam_paper_target` | 参考范围：`dept` / `account` 两类目标 |
| `sp_exam_record` | 答卷：第几次、状态、开始/截止时间、交卷时间、用时、得分、是否通过、交卷方式 |
| `sp_exam_answer` | 逐题作答：题型与正确答案快照、考生答案、本题分值与得分 |

### 界面体验

#### 登录页

![登录页](docs/images/login.jpg)

- **动态背景**：独立组件 `frontend/src/components/StarryBackdrop.vue`，Canvas 绘制三段径向渐变打底 + 暖色光斑 + 暗角；星星、吊饰、纸飞机、手绘涂鸦与左下立体星星随鼠标视差缓慢漂浮、摆动、自转。右上角时钟区域的吊饰会自动收短，避让时间文字。
- **实时时钟**：右上角手写体大号时间 + 秒 + 英文星期 + 日期。
- **登录卡片**：半透明 + 背景模糊 + 进场动画，输入框聚焦有光圈，验证码悬停微动；覆盖 Element Plus 暗色变量，保证暗夜主题下文字可读。
- **降级与适配**：`ResizeObserver` 自适应尺寸；`prefers-reduced-motion` 下停掉全部动效只保留静态画面；窄屏（< 700px）隐藏装饰元素。

#### 工作台

![工作台](docs/images/dashboard.jpg)

- **问候横幅**：按时段切换「早上好 / 中午好 / 下午好 / 晚上好 / 夜深了」，展示账号名、数据范围与角色中文名，右侧为秒级实时日期时间和纸飞机虚线装饰，配色全部取自主题渐变变量。
- **统计卡片**：渐变图标 + 同图标超淡水印 + 大号数字（登录后从旧值滚动到新值），悬停上浮并展开底部主色条；`prefers-reduced-motion` 下取消滚动动画。
- **通知公告**：整行可点展开正文，Markdown 安全渲染，无通知时展示空状态。
- **快捷入口**：从动态路由自动提取可见叶子菜单（最多 8 个，跳过工作台），点击直达对应页面。
- **响应式**：1100px 以下双栏转单栏，700px 以下隐藏横幅装饰并压缩卡片间距。

## 文档

- **用户操作手册**：[docs/USER_GUIDE.md](docs/USER_GUIDE.md)
- **开发者文档**：[docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md)

## 目录结构

```
shengnan-admin/
├── backend/    # Spring Boot 后端
│   └── src/main/resources/sql/   # init.sql（全量表）/ notice.sql、exam.sql（增量升级）
├── frontend/   # Vue 3 前端
├── sql/        # 外置自定义 SQL，启动时自动执行（V1__xxx.sql 按文件名顺序）
├── docs/       # 用户手册 + 开发文档 + 截图
├── LICENSE     # MIT 许可证
└── README.md
```

## 安全提示

定时任务支持执行 Shell 脚本与运行时编译 Java 代码，属于高危能力，受独立权限 `job:script` 保护，请仅授予可信管理员。生产环境务必修改 `application.yml` 中的 JWT 密钥与数据库密码，并将 `platform.cookie.secure` 改为 `true`（需 HTTPS 部署）。

认证令牌通过 `HttpOnly + SameSite` Cookie 下发，页面脚本无法读取，配合前端「HTML 转义 + 白名单标签生成」的 Markdown 渲染，形成针对 XSS 的纵深防御。

## 许可证

本项目采用 [MIT License](LICENSE) 开源，可自由用于个人与商业项目，无需保留除版权声明外的额外限制。

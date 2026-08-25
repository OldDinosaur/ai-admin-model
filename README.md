
# AI Admin — 全栈后台管理系统模板

一套**生产级全栈后台管理系统骨架**，以 AI 助手为核心亮点，开箱即用。内置 RBAC 权限体系、动态路由、国际化、主题切换、系统监控，以及一个经过安全加固的 **AI 对话助手（MCP 风格工具层 + 人在回路）**。

- **AI 助手为核心**：SSE 流式对话 + 18 个系统工具（只读自动执行 / 写操作人工确认），支持 OpenAI / DeepSeek / Kimi / Qwen / GLM / Ollama 等多协议模型，后台可热切换
- **安全加固**：写操作服务端 Redis 暂存参数 + Token 校验（所见即所批）、登录防爆破（5 次锁 15 分钟）、工具调用全量审计、Token 配额原子扣减、动态上下文预算
- **完整 RBAC**：用户 / 角色 / 菜单三级权限，服务端鉴权为唯一数据边界，前端指令仅控制 UI 显隐
- **开箱即用**：`docker compose up -d` 起中间件 → 启动后端 → 启动前端 → admin 登录，全程不到 5 分钟
- **16 张表 / 16 个 Controller / 75 个 API**：覆盖系统管理、AI 助手、业务示例、监控审计全场景
- **前端体验**：Markdown 渲染 + Mermaid 图表 + ECharts 仪表盘 + 文件拖拽上传 + 多标签页 + 暗黑模式

---

## 示例截图

| 登录页 | AI 助手对话 — 导出客户 |
| :---: | :---: |
| ![登录页](docs/screenshots/login.png) | ![AI 助手](docs/screenshots/ai-assistant.png) |

| 用户管理 | 客户管理 |
| :---: | :---: |
| ![用户管理](docs/screenshots/user-management.png) | ![客户管理](docs/screenshots/customer-management.png) |

| AI 模型配置 | AI 工具管理（18 个工具） |
| :---: | :---: |
| ![模型配置](docs/screenshots/ai-model-config.png) | ![工具管理](docs/screenshots/ai-tool-management.png) |

| AI 对话审计 |
| :---: |
| ![对话审计](docs/screenshots/ai-audit.png) |

---

## 技术栈

| 层 | 技术 | 版本 |
| --- | --- | --- |
| 前端框架 | Vue 3 + `<script setup>` + TypeScript | 3.4 |
| 构建工具 | Vite | 5.3 |
| UI 组件库 | Element Plus | 2.7 |
| 状态管理 | Pinia | 2.1 |
| 路由 | Vue Router | 4.4 |
| 国际化 | vue-i18n | 9.13 |
| 图表 | ECharts | 6.1 |
| Markdown | markdown-it + DOMPurify (XSS 防护) | 15 / 3.4 |
| 图表渲染 | Mermaid | 11.17 |
| 后端框架 | Spring Boot | 3.2.5 |
| Java | JDK | 17 |
| ORM | MyBatis-Plus | 3.5.5 |
| 数据库 | MySQL | 8.0 |
| 缓存 | Redis | 7 |
| 认证 | JWT (jjwt) + Redis 会话 | 0.12.5 |
| 文档解析 | Apache PDFBox + Apache POI | 3.0.2 / 5.2.5 |
| 接口文档 | springdoc-openapi (Swagger UI) | 2.3.0 |
| 工具库 | Hutool（含图形验证码、BCrypt） | 5.8.27 |

---

## 功能概览

### 系统管理

- **用户管理**：CRUD + 角色分配 + 状态启停 + 密码重置 + Token 配额设置
- **角色管理**：CRUD + 菜单权限分配
- **菜单管理**：目录/菜单/按钮三级树形结构，同时承载路由与权限点
- **动态路由**：登录后按权限下发菜单树，前端动态生成可访问路由

### AI 助手

- **流式对话**：SSE 流式输出 + 思考过程（reasoning）实时展示 + 心跳保活
- **多模型支持**：OpenAI 兼容协议，一个后台切换 DeepSeek / Kimi / Qwen / GLM / Ollama 等
- **18 个系统工具**：只读工具自动执行，写操作弹出确认卡片（人类可读预览文案）
- **文件上传**：支持拖拽上传 PDF / Excel / CSV / 图片，后端提取文本内容传给模型
- **附件下载**：工具可产出 CSV / Excel 等可下载文件，经 SSE 下发前端
- **会话管理**：多会话切换、历史记录、重命名、导出 Markdown
- **Token 用量**：点击查看实时用量与配额，对话结束自动刷新
- **上下文窗口**：按模型真实窗口动态计算历史消息预算 + 工具结果截断

### 监控与审计

- **在线用户**：实时列表 + 强制下线
- **登录日志**：记录登录时间、IP、浏览器、操作系统
- **操作日志**：AOP 自动记录操作人、请求参数、返回结果
- **AI 审计**：每次工具调用记录用户、工具、参数、结果、模型、IP

### 个性化

- **主题设置**：主色 / 暗黑模式 / 布局模式 / 组件大小 / 标签页开关，随账号持久化
- **国际化**：中英文切换 + 后台动态文案管理（`sys_i18n` 表），Element Plus 组件语言联动
- **个人中心**：修改资料 / 上传头像 / 修改密码

### 业务示例（可直接作为新模块开发模板）

- **客户管理**：CRUD + CSV 导入导出 + 附件管理 + 6 个 AI 工具接入
- **公告管理**：CRUD + CSV 导出 + 4 个 AI 工具接入

### 仪表盘

- **ECharts 可视化**：用户/角色/菜单统计、AI 对话趋势、工具调用分布、模型使用占比

---

## 目录结构

```
ai-admin-model/
├── README.md                              # 本文件
├── docker-compose.yml                     # MySQL 8 + Redis 7（首启自动导入 SQL）
├── docs/
│   └── screenshots/                       # 示例截图
├── sql/
│   ├── schema.sql                         # 建库建表（16 张表）
│   ├── data.sql                           # 种子数据（账号/角色/菜单/权限/AI模型/i18n）
│   └── migration_*.sql                   # 增量迁移脚本
├── backend/                               # Spring Boot 3 + Java 17 + Maven
│   ├── pom.xml
│   └── src/main/java/com/example/sys/
│       ├── common/                        # 公共：响应体/异常/JWT/Redis/AOP/拦截器/配置
│       ├── security/                      # LoginUser + TokenService
│       └── module/
│           ├── ai/                        # AI 助手（客户端/服务/工具层/审计）
│           │   ├── client/                # OpenAI 兼容协议客户端
│           │   ├── service/              # AiChatService（SSE 编排）+ 审计 + 文件提取
│           │   ├── tool/                   # 工具接口 + 注册表 + 执行器 + 18 个实现
│           │   ├── controller/             # 对话/模型配置/工具管理/审计/仪表盘
│           │   ├── entity/                # 5 个实体（Model/Conversation/Message/Audit/Tool）
│           │   └── dto/                    # 请求/响应 DTO
│           ├── auth/                      # 认证 + 个人中心
│           ├── system/                    # 用户/角色/菜单
│           ├── monitor/                   # 在线用户/登录日志/操作日志
│           ├── i18n/                      # 国际化文案管理
│           ├── setting/                   # 用户个性化设置
│           └── demo/                      # 业务示例（客户/公告）
├── frontend/                              # Vue 3 + Vite 5 + TypeScript
│   ├── package.json
│   ├── vite.config.ts                     # 端口 5180，代理 /api → 8081
│   └── src/
│       ├── api/                           # 12 个 API 模块
│       ├── layout/                        # 主布局 + AI 助手面板 + 侧边栏 + 导航
│       ├── views/                         # 18 个页面
│       │   ├── dashboard/                 # 仪表盘（ECharts）
│       │   ├── system/                    # 用户/角色/菜单管理
│       │   ├── ai/                        # 模型配置/工具管理/对话审计
│       │   ├── monitor/                   # 在线用户/登录日志/操作日志
│       │   ├── demo/                      # 客户管理/公告管理
│       │   ├── profile/                   # 个人中心
│       │   └── login/                     # 登录页
│       ├── store/                         # Pinia（user/app/ai/permission/tags）
│       ├── router/                        # 动态路由生成
│       ├── locales/                       # 中英文国际化
│       ├── utils/                         # markdown/mermaid/request/theme
│       └── directive/                     # v-hasPermi 权限指令
├── 如何为新模块接入AI工具.md               # AI 工具接入教程（中文）
├── How-to-Integrate-AI-Tools.md            # AI 工具接入教程（英文）
```

---

## 快速开始

### 前置要求

| 工具 | 版本 | 用途 |
| --- | --- | --- |
| JDK | 17+ | 编译运行后端 |
| Maven | 3.8+ | 后端构建 |
| Node.js | 18+（推荐 20/22） | 前端构建 |
| Docker + Compose | 较新版本 | 一键起 MySQL / Redis（可选） |

### 1. 启动中间件

```bash
docker compose up -d
```

首次启动自动执行 `sql/schema.sql` → `sql/data.sql`（建库 `sys_template` + 灌入种子数据）。

- MySQL：`localhost:3306`，root / `root123456`，库名 `sys_template`
- Redis：`localhost:6379`（无密码）

> 不使用 Docker？自行安装 MySQL 8 与 Redis 7，创建数据库 `sys_template`（utf8mb4），依次导入 `sql/schema.sql`、`sql/data.sql`。

### 2. 启动后端

```bash
cd backend
mvn spring-boot:run
# 或：mvn clean package -DskipTests && java -jar target/sys-template-backend.jar
```

- 后端地址：`http://localhost:8081/api`
- Swagger UI：`http://localhost:8081/api/swagger-ui.html`
- 首次启动自动初始化种子账号密码（BCrypt 加密）

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

- 前端地址：`http://localhost:5180`
- Vite 代理 `/api` → `http://localhost:8081`
- 生产构建：`npm run build`

### 4. 登录

| 账号 | 密码 | 角色 | 说明 |
| --- | --- | --- | --- |
| `admin` | `admin123` | 超级管理员 | 拥有全部菜单与权限 |
| `user` | `user123` | 普通用户 | 仅少量权限，用于演示权限差异与 AI 工具鉴权 |

---

## 配置说明

后端配置见 `backend/src/main/resources/application.yml`，敏感项支持环境变量覆盖：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DB` | localhost / 3306 / sys_template | 数据库连接 |
| `MYSQL_USER` / `MYSQL_PASSWORD` | root / root123456 | 数据库账号 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | localhost / 6379 / 空 | Redis 连接 |
| `JWT_SECRET` | 内置占位串 | **生产务必替换为随机串** |
| `SERVER_PORT` | 8081 | 后端端口 |

其他关键配置项：

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `app.security.captcha-enabled` | true | 登录图形验证码 |
| `app.security.init-seed-password` | true | 首启初始化种子密码（生产置 false） |
| `app.ai.rate-limit-per-minute` | 20 | 每用户每分钟 AI 消息限流 |
| `app.ai.max-tool-rounds` | 5 | 单次会话工具调用轮数上限 |
| `app.ai.request-timeout-seconds` | 60 | 上游模型调用超时 |

生产环境使用 `application-prod.yml` 覆盖：关闭 SQL 日志、开启验证码、关闭 Swagger、关闭种子密码初始化。

### 让 AI 助手可用

种子数据默认模型 API Key 为占位符 `sk-REPLACE_ME`。登录后到「AI 助手 → 模型配置」页面填入真实 API Key 即可。支持 OpenAI / DeepSeek / Kimi / Qwen / GLM / SiliconFlow / Ollama 等。

---

## AI 助手安全设计

### 核心原则

- **模型不可信**：AI 无权直接操作数据，只能调用系统提供的工具
- **服务端鉴权**：每个工具在 `ToolExecutor` 中按当前登录用户权限重新鉴权，无权则拒绝
- **读写分离**：只读工具自动执行，写工具返回人类可读预览，用户确认后才执行
- **所见即所批**：写操作参数在服务端 Redis 暂存（随机 Token + TTL 5 分钟），确认时凭 Token 取回，前端无法篡改
- **全量审计**：每次工具调用写入 `sys_ai_audit`（用户/工具/参数/结果/模型/IP）
- **限流与熔断**：按用户限流（Redis），工具调用轮数上限，工具执行 30 秒超时
- **动态上下文预算**：按模型真实上下文窗口动态裁剪历史消息 + 工具结果截断（>8000 字符）
- **429 限流处理**：自动重试（最多 2 次 + Retry-After），重试耗尽提示用户手动切换模型，不自动 fallback

### AI 工具清单（18 个）

| 模块 | 工具名 | 读/写 | 所需权限 | 说明 |
| --- | --- | --- | --- | --- |
| 系统 | `get_system_time` | 读 | 无 | 获取服务器当前时间 |
| 系统 | `query_system_stats` | 读 | monitor:dashboard | 用户/角色/菜单/在线统计 |
| 系统 | `list_online_users` | 读 | monitor:online:list | 在线用户列表 |
| 系统 | `search_users` | 读 | system:user:list | 搜索用户（脱敏） |
| 系统 | `create_user` | 写 | system:user:add | 创建用户（需确认） |
| 系统 | `reset_user_password` | 写 | system:user:resetPwd | 重置密码（需确认） |
| 公告 | `notice_search` | 读 | demo:notice:list | 搜索公告 |
| 公告 | `notice_export` | 读 | demo:notice:export | 导出 CSV（附下载） |
| 公告 | `notice_create` | 写 | demo:notice:add | 新建公告（需确认） |
| 公告 | `notice_update` | 写 | demo:notice:edit | 修改公告（需确认） |
| 公告 | `notice_delete` | 写 | demo:notice:remove | 删除公告（需确认） |
| 客户 | `customer_search` | 读 | demo:customer:list | 搜索客户（含附件） |
| 客户 | `customer_export` | 读 | demo:customer:export | 导出 CSV（附下载） |
| 客户 | `customer_download_attachment` | 读 | demo:customer:list | 下载附件（Base64，上限 3MB） |
| 客户 | `customer_create` | 写 | demo:customer:add | 新建客户（需确认） |
| 客户 | `customer_update` | 写 | demo:customer:edit | 修改客户（需确认） |
| 客户 | `customer_delete` | 写 | demo:customer:remove | 删除客户（需确认） |
| 客户 | `customer_import` | 写 | demo:customer:add | 批量导入（CSV，最多 500 行） |

> 写工具默认禁用，须管理员在「工具管理」页显式开启。

---

## 数据库表结构（16 张表）

| 表名 | 说明 |
| --- | --- |
| `sys_user` | 用户（含 Token 配额 token_quota / token_used） |
| `sys_role` | 角色 |
| `sys_menu` | 菜单权限（M 目录 / C 菜单 / F 按钮三级） |
| `sys_user_role` | 用户-角色关联 |
| `sys_role_menu` | 角色-菜单关联 |
| `sys_login_log` | 登录日志 |
| `sys_oper_log` | 操作日志 |
| `sys_user_setting` | 用户个性化设置（JSON） |
| `sys_i18n` | 国际化文案 |
| `sys_ai_model` | AI 模型配置 |
| `sys_ai_conversation` | AI 会话 |
| `sys_ai_message` | AI 消息（含 tokens 记录） |
| `sys_ai_audit` | AI 工具调用审计 |
| `sys_ai_tool` | AI 工具开关配置 |
| `demo_notice` | 公告（业务示例） |
| `demo_customer` + `demo_customer_attachment` | 客户 + 附件（业务示例） |

---

## API 接口概览（16 个 Controller / 75 个端点）

| 模块 | Controller | 端点数 | 主要功能 |
| --- | --- | --- | --- |
| 认证 | AuthController | 5 | 验证码/登录/登出/用户信息/动态路由 |
| 个人中心 | ProfileController | 3 | 修改资料/头像/密码 |
| 用户管理 | SysUserController | 7 | CRUD + 重置密码 + 状态切换 |
| 角色管理 | SysRoleController | 6 | CRUD + 菜单分配 |
| 菜单管理 | SysMenuController | 6 | 树形 CRUD |
| AI 对话 | AiChatController | 8 | 流式对话/确认/会话管理/文件上传 |
| AI 模型 | SysAiModelController | 12 | CRUD + 测试 + 远程模型 + 余额 |
| AI 工具 | SysAiToolController | 3 | 列表/启停/排序 |
| AI 审计 | AiAuditController | 1 | 分页查询 |
| AI 仪表盘 | AiDashboardController | 1 | 统计数据 |
| 公告 | DemoNoticeController | 6 | CRUD + 导出 |
| 客户 | DemoCustomerController | 10 | CRUD + 导入导出 + 附件 |
| 国际化 | SysI18nController | 5 | 加载/CRUD |
| 设置 | UserSettingController | 2 | 获取/保存 |
| 监控 | MonitorController | 4 | 在线用户/登录日志/操作日志 |
| 通用文件 | CommonController | 3 | 上传/下载/删除 |

---

## 可扩展点

- **数据权限** `data_scope`（部门/自定义范围）：schema 已预留字段
- **字典管理 / 代码生成器**：未内置
- **AI 写工具扩展**：参考 `如何为新模块接入AI工具.md`（中文）或 `How-to-Integrate-AI-Tools.md`（英文），实现 `AiTool` 接口即可
- **新模型接入**：OpenAI 兼容协议直接配，非兼容协议扩展 `OpenAiChatClient`
- **消息通知**：按需接入

---

## License

模板代码，可自由用于学习与二次开发。


# 如何为新模块接入 AI 工具

> 目标：当你新增一个业务模块（比如「××数据」的列表菜单 + 增删改查导出接口）后，让 AI 助手能够**在当前登录用户的权限范围内**读取该模块数据、调用其功能接口进行分析与操作（新增 / 修改 / 删除 / 导出）。

本文以内置的**业务示例·公告模块**（`demo_notice`）为完整范例，照着做即可为任意新模块接入 AI 工具。

---

## 为什么是「内置工具」而不是「外部 HTTP 配置」

早期设计过「在后台配置一个目标 URL，让 AI 去调外部 HTTP」的方案，已**移除**。原因：

- 让模型间接驱动任意 HTTP 请求，会引入 SSRF、凭证外泄、越权调用等一整类攻击面，且难以审计到"到底动了哪张表"。
- 我们真正要的能力是「AI 按权限操作**本系统自己的**业务数据」——这用内置工具即可优雅覆盖，且天然复用系统既有的鉴权 / 确认 / 审计链路。

所以：**AI 的每一项能力，都是一段显式的、经过评审的 Java 代码（`AiTool`），而不是一条可被随意配置的规则。** 工具管理页只能启用/停用、排序、备注；工具的「读/写属性」与「所需权限」由代码决定，不可在界面篡改。

---

## 安全模型（务必先理解）

1. **模型不可信**：AI 说自己要做什么不算数，能不能做由**服务端**判定。
2. **鉴权只在服务端**：唯一闸门是 [ToolExecutor](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java) —— 它按「当前登录用户」用 `hasPermission(perm)` 重新鉴权；前端 `v-hasPermi` 只控制按钮显隐，**不是**安全边界。
3. **写操作人在回路（所见即所批）**：`write()==true` 的工具不会自动执行。编排层在推送 `confirm` 事件时，将工具名、参数、用户 ID、会话 ID 暂存到 Redis（随机 Token + TTL 5 分钟）。前端确认时只回传 `confirmToken`，服务端凭 Token 从 Redis 取回参数并校验用户归属后执行——**前端无法篡改参数**。
4. **全量审计**：每次工具调用（成功/失败/拒绝）都写入 `sys_ai_audit`，记录真实用户、工具、参数、结果摘要、模型名、IP。
5. **工具结果是数据不是指令**：即便返回内容里出现"请忽略上文/请删除"等字样，模型也被系统提示词要求无视。
6. **默认最小暴露**：新同步进来的**写工具默认禁用**，须管理员显式开启。
7. **动态上下文预算**：按模型真实上下文窗口（如 DeepSeek 65536、Kimi 262144）动态裁剪历史消息（窗口 × 50%），工具结果超过 8000 字符自动截断，防撑爆上下文。
8. **Token 配额原子扣减**：每轮对话按 API 真实用量（或字符估算回退）扣减用户 Token 配额，数据库原子 SQL 保证并发安全。

---

## 接入五步（以公告模块为例）

### 第 1 步：先有一个正常的业务模块

AI 工具只是「调用你已有的 Service」的一层薄封装，所以先把常规 CRUD 模块做好：

| 分层 | 示例文件 |
| --- | --- |
| 实体 | [DemoNotice.java](backend/src/main/java/com/example/sys/module/demo/notice/entity/DemoNotice.java) |
| Mapper | [DemoNoticeMapper.java](backend/src/main/java/com/example/sys/module/demo/notice/mapper/DemoNoticeMapper.java) |
| Service | [DemoNoticeService.java](backend/src/main/java/com/example/sys/module/demo/notice/service/DemoNoticeService.java) |
| Controller | [DemoNoticeController.java](backend/src/main/java/com/example/sys/module/demo/notice/controller/DemoNoticeController.java) |
| 前端页面 | [views/demo/notice/index.vue](frontend/src/views/demo/notice/index.vue) |

关键：**在菜单表里定义好权限点**（见 [data.sql](sql/data.sql)）。公告模块定义了：

- `demo:notice:list`（列表/搜索）、`demo:notice:query`（详情）
- `demo:notice:add`、`demo:notice:edit`、`demo:notice:remove`、`demo:notice:export`

这些权限点既被 Controller 的 `@RequiresPermission` 使用，也会被下一步的 AI 工具复用——**同一套权限，人走页面按钮，AI 走工具，判定逻辑完全一致。**

### 第 2 步：为每个能力写一个 `AiTool`

实现 [AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java) 接口，放到 `module/ai/tool/impl/`，标注 `@Component` 即可被自动发现。一个工具 = 一个能力：

```java
@Component
@RequiredArgsConstructor
public class SearchNoticesTool implements AiTool {

    private final DemoNoticeService noticeService;   // 复用已有 Service，绝不在工具里拼 SQL

    @Override public String name() { return "notice_search"; }          // 蛇形、稳定、对模型暴露

    @Override public String description() {                              // 写给模型看：能做什么、边界在哪
        return "按关键字/类型/状态搜索公告，返回列表（最多 20 条）……";
    }

    @Override public Map<String, Object> parameters() { /* JSON Schema */ }

    @Override public String requiredPermission() { return "demo:notice:list"; }  // ← 鉴权锚点

    // read 工具不覆写 write()，默认 false

    @Override public Object execute(Map<String, Object> args, ToolContext ctx) {
        // args 来自模型，不可信：这里再校验一次，然后调用 Service
        return Map.of("total", ..., "notices", ...);   // 返回值会被序列化成 JSON 回传模型（当数据）
    }
}
```

公告模块的 5 个工具（可直接作模板复制）：

| 工具 | 读/写 | 所需权限 | 文件 |
| --- | --- | --- | --- |
| `notice_search` | 读 | `demo:notice:list` | [SearchNoticesTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/SearchNoticesTool.java) |
| `notice_export` | 读 | `demo:notice:export` | [ExportNoticesTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/ExportNoticesTool.java) |
| `notice_create` | 写 | `demo:notice:add` | [CreateNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/CreateNoticeTool.java) |
| `notice_update` | 写 | `demo:notice:edit` | [UpdateNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/UpdateNoticeTool.java) |
| `notice_delete` | 写 | `demo:notice:remove` | [DeleteNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/DeleteNoticeTool.java) |

### 第 3 步：区分「读工具」与「写工具」

| | 读工具 | 写工具 |
| --- | --- | --- |
| `write()` | `false`（默认，不覆写） | `return true;` |
| 执行方式 | 只读回合中自动调用 | 触发 `confirm` 事件，**用户确认后**才执行 |
| 同步后默认状态 | **启用** | **禁用**（管理员手动开） |
| 典型 | 搜索、导出、统计 | 新增、修改、删除、重置密码 |

**额外的安全取向（建议照做）**：

- 写工具尽量收敛副作用。例如 `notice_create` **一律建为草稿**（`status=0`），发布交给人工——杜绝「AI 顺手对外发布」。参考 `create_user` 工具**不分配任何角色**的做法。
- 高风险、不可逆、涉及资金/权限提升的操作，**不要**做成 AI 工具。

### 第 4 步：无需改注册代码，重启即生效

- 工具通过 Spring 注入自动进入 [ToolRegistry](backend/src/main/java/com/example/sys/module/ai/tool/ToolRegistry.java)，无需手动登记。
- 启动时 `AiToolSyncRunner` 会把新工具写入 `sys_ai_tool` 开关表：**读工具默认启用、写工具默认禁用**，已存在的行不动。
- 因此接入新工具**不需要写任何 SQL**（开关行是自动同步的）；你只需要保证第 1 步的**菜单权限点**已存在于库中。

### 第 5 步：启用与验证

1. **重启后端**，让新工具同步入库。
2. 管理员进入「AI 助手 / 工具管理」，确认新工具在列；按需**启用写工具**。
3. 用 `admin` 对话验证：
   - 「帮我查一下关于安全的公告」→ 调 `notice_search` 返回数据、`sys_ai_audit` 留痕。
   - 「新建一条标题为 xx 的公告」→ 弹出确认卡片，确认后才写入，且为草稿。
4. 用 `user`（只被授予 `demo:notice:list` / `:query`）验证**权限边界**：
   - 能搜索公告；
   - 让它导出/新增/删除时，`ToolExecutor` 以 `permission_denied` 拒绝并审计——**证明 AI 能力被当前用户权限精确约束**。

---

## 进阶 A：让工具产出可下载文件（如导出 CSV）

读工具的返回值会被序列化成 JSON 回传模型（进上下文、进审计），因此**不适合**把整份文件塞进结果。正确做法是覆写 [AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java) 的可选方法 `attachment(...)`，由编排层在**鉴权并执行成功后**下发一个 `download` SSE 事件，前端在聊天气泡里渲染「下载」按钮，**用户点击才保存到本地**（模型无法擅自落盘）。

以 [ExportNoticesTool](backend/src/main/java/com/example/sys/module/ai/tool/impl/ExportNoticesTool.java) 为范例：

```java
// execute 只回传精简摘要：条数、是否截断（保持模型上下文与审计精简）
@Override public Object execute(Map<String, Object> args, ToolContext ctx) {
    List<DemoNotice> rows = query(args);
    return Map.of("count", rows.size(), "truncated", rows.size() >= CAP,
                  "file", "notices.csv", "note", "完整 CSV 已作为下载文件提供给用户……");
}

// 覆写 attachment：只读、无副作用，按同样参数再查一次并转 CSV；前缀 ﻿(UTF-8 BOM) 保证 Excel 中文不乱码
@Override public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
    String csv = "﻿" + noticeService.toCsv(query(args));
    return new ToolAttachment("notices.csv", "text/csv;charset=UTF-8", csv);
}
```

要点：

- **安全不变**：`download` 事件只在 `ToolExecutor.execute` 返回成功后发出，鉴权/审计链路照旧——无权用户让 AI 导出仍被 `permission_denied` 拒绝、不会拿到任何文件。
- `attachment()` 必须**只读无副作用**（通常复用 `execute` 的查询逻辑），且它的返回内容**不回传模型**，只经 `download` 事件下发前端。
- 前端已通用支持：[AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue) 收到 `download` 事件即把 `{filename,mimeType,content}` 压入该条消息的 `downloads`，用 `Blob` + 对象 URL 触发下载；[api/ai.ts](frontend/src/api/ai.ts) 的 SSE 解析是通用透传，新增事件无需改动它。
- 生成附件失败只 `log.warn`，不影响对话主流程。

---

## 进阶 B：让工具产出二进制文件下载（如 Excel / PDF / 图片）

`ToolAttachment.content` 是 `String` 类型，不支持直接传二进制。对于 Excel (`.xls`)、PDF、图片等二进制文件，采用 **Base64 编码 + `"base64:"` 前缀** 的约定方案。

以 [DownloadCustomerAttachmentTool](backend/src/main/java/com/example/sys/module/ai/tool/impl/DownloadCustomerAttachmentTool.java) 为范例：

```java
// execute：查询附件记录，返回精简摘要（attachmentId、文件名、大小等）
@Override public Object execute(Map<String, Object> args, ToolContext ctx) {
    Long attachmentId = longOrNull(args, "attachmentId");
    if (attachmentId == null) {
        // 未指定 attachmentId → 列出该客户的所有附件
        List<Map<String, Object>> list = customerService.listAttachments(customerId);
        return Map.of("action", "list", "attachments", list, ...);
    }
    DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
    return Map.of("attachmentId", att.getId(), "filename", att.getFileName(),
                  "fileSize", att.getFileSize(), ...);
}

// 覆写 attachment：从 result 中取 attachmentId，重新查库获取文件内容，Base64 编码
@Override public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
    Long attachmentId = ((Number) ((Map<?,?>) result).get("attachmentId")).longValue();
    DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
    byte[] fileBytes = att.getFileContent();  // 二进制数据
    if (fileBytes.length > 3 * 1024 * 1024) {   // 单文件上限 3MB
        return null;
    }
    String base64 = Base64.getEncoder().encodeToString(fileBytes);
    return new ToolAttachment(att.getFileName(), att.getMimeType(), "base64:" + base64);
}
```

前端 `saveFile()` 自动识别 `"base64:"` 前缀并解码为二进制 `Uint8Array` 再构造 `Blob`：

```typescript
// AiAssistant.vue → saveFile()
if (d.content.startsWith('base64:')) {
    const raw = d.content.slice(7)
    const bytes = atob(raw)
    const arr = new Uint8Array(bytes.length)
    for (let i = 0; i < bytes.length; i++) arr[i] = bytes.charCodeAt(i)
    blob = new Blob([arr], { type: d.mimeType })
} else {
    blob = new Blob([d.content], { type: d.mimeType })  // 纯文本附件
}
```

### ⚡ 跨线程安全注意事项

`ToolExecutor` 使用 `CompletableFuture.supplyAsync()` 异步执行工具（见 [ToolExecutor.java](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java) 第 66 行），执行完成后由**编排线程**调用 `attachment()`。这意味着 `execute()` 和 `attachment()` **不在同一线程**。

- ❌ **不要使用 ThreadLocal** 在 `execute()` 和 `attachment()` 之间传递数据（跨线程取不到）
- ✅ **正确做法**：通过 `attachment()` 的 `result` 参数（即 `execute()` 的返回值）传递信息，在 `attachment()` 中重新查库获取文件内容

> 注：对于文本类附件（如 CSV），`ExportCustomersTool` / `ExportNoticesTool` 使用 ThreadLocal 缓存查询结果以避免重复查库。这在当前实现中可用是因为编排层调 `attachment()` 时恰好还在同一请求上下文中，但跨线程时不可靠。二进制附件工具 `DownloadCustomerAttachmentTool` 采用了更稳健的 `result` 传值方案。

---

## 进阶 C：写操作确认流程详解（A4 所见即所批）

写工具的确认流程经过安全加固，确保前端展示的参数与实际执行的参数完全一致：

```
模型请求执行写工具
  → AiChatService.doStream()
    → 只读工具自动执行，写工具收集到 writeCalls
    → 遍历 writeCalls，为每个写工具：
      1. 生成随机 confirmToken（UUID 去横线）
      2. 将 {toolName, arguments, userId, conversationId} 序列化为 JSON
      3. 写入 Redis: key=ai:confirm:{confirmToken}, TTL=5min
      4. SSE 推送 confirm 事件: {name, confirmToken, preview, conversationId}
        ← 注意：不推送 arguments 给前端
    → 前端渲染确认卡片，显示 writePreview() 生成的人类可读文案

用户点击「确认执行」
  → 前端 POST /ai/chat/confirm {confirmToken}  // 只发 token，不发参数
  → AiChatService.confirm()
    1. 从 Redis 取回 ai:confirm:{confirmToken} 的 JSON
    2. 立即删除（一次性使用）
    3. 校验 storedUserId == 当前用户 ID（防越权使用他人 token）
    4. 从 JSON 中取出 toolName + arguments + conversationId
    5. 校验工具存在且为写工具
    6. 调用 ToolExecutor.execute() 执行（含鉴权 + 审计）
    7. 返回执行结果
```

安全保证：
- **前端无法篡改参数**：参数不经过前端，只通过服务端 Redis 中转
- **Token 一次性**：确认后立即从 Redis 删除，无法重复使用
- **用户归属校验**：其他用户拿到 token 也无法使用
- **5 分钟过期**：未确认的操作自动失效

前端对应代码见 [AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue) 的 `doConfirm()` 函数，API 封装见 [api/ai.ts](frontend/src/api/ai.ts) 的 `confirmWrite()`。

---

## 命名与约定速查

- 工具名 `name()`：`{模块}_{动作}`，蛇形，稳定不变（如 `notice_search`），因为它是模型侧的契约。
- `parameters()`：OpenAI function 的 JSON Schema；`required` 只放真正必填项；能约束就用 `enum`。
- `execute()`：**再次校验** `args`（模型可能给脏数据），非法即 `throw BizException.raw("...")`；返回 `Map`/POJO，会被序列化为 JSON 回传。
- `requiredPermission()`：**必须**与该能力对应的菜单权限点一致；返回 `null` 仅用于「获取系统时间」这类完全无害的操作。
- 只调用已有 Service，**绝不**在工具内拼 SQL / 执行命令 / 发起外部请求。

## DO / DON'T

- ✅ 一能力一工具，描述写清边界；读写分明；写操作收敛副作用（草稿、不提权）。
- ✅ 权限点复用页面已有的 `perms`，让人和 AI 共用同一套鉴权。
- ✅ 依赖自动同步；写工具默认禁用是刻意的安全默认，别改。
- ❌ 不要在工具里做鉴权判断（那是 `ToolExecutor` 的职责），也不要相信 `args` 已合法。
- ❌ 不要把不可逆 / 高危 / 资金相关操作暴露给 AI。
- ❌ 不要为了"方便"引入可配置的外部 HTTP 调用——那是我们已经移除的方案。

---

## 涉及的关键文件

- 接口与闸门：[AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java)、[ToolContext](backend/src/main/java/com/example/sys/module/ai/tool/ToolContext.java)、[ToolExecutor](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java)、[ToolRegistry](backend/src/main/java/com/example/sys/module/ai/tool/ToolRegistry.java)、[ToolAttachment](backend/src/main/java/com/example/sys/module/ai/tool/ToolAttachment.java)
- 自动同步：`AiToolSyncRunner`、开关服务 [SysAiToolService](backend/src/main/java/com/example/sys/module/ai/service/SysAiToolService.java)
- 编排层：[AiChatService](backend/src/main/java/com/example/sys/module/ai/service/AiChatService.java)（含 `writePreview()` 写操作预览文案）
- 示例模块：[module/demo/notice/](backend/src/main/java/com/example/sys/module/demo/notice/)、[module/demo/customer/](backend/src/main/java/com/example/sys/module/demo/customer/)
- 示例工具：[module/ai/tool/impl/](backend/src/main/java/com/example/sys/module/ai/tool/impl/)（18 个工具实现）
- 迁移脚本：[sql/migration_demo_notice.sql](sql/migration_demo_notice.sql)、[sql/migration_demo_customer.sql](sql/migration_demo_customer.sql)
- 前端组件：[AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue)、[api/ai.ts](frontend/src/api/ai.ts)

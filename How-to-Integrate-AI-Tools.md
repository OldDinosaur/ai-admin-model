---
AIGC:
  ContentProducer: '001191110102MAD55U9H0F10002'
  ContentPropagator: '001191110102MAD55U9H0F10002'
  Label: '1'
  ProduceID: 'db0e821c-6536-40d6-a523-7ec2a6ac2f42'
  PropagateID: 'db0e821c-6536-40d6-a523-7ec2a6ac2f42'
  ReservedCode1: 'f9e22b56-a0d3-4332-9f5b-2c9a2cc3deab'
  ReservedCode2: 'f9e22b56-a0d3-4332-9f5b-2c9a2cc3deab'
---

# How to Integrate AI Tools for New Modules

> Goal: After you add a new business module (e.g., a list menu with CRUD + export endpoints), enable the AI assistant to **read module data and invoke its API endpoints within the current logged-in user's permissions** for analysis and operations (create / update / delete / export).

This guide uses the built-in **demo Notice module** (`demo_notice`) as a complete example. Follow along to integrate AI tools for any new module.

---

## Why "Built-in Tools" Instead of "External HTTP Configuration"

An earlier design allowed configuring a target URL for the AI to call external HTTP endpoints. This was **removed** because:

- Letting the model drive arbitrary HTTP requests introduces SSRF, credential leakage, and unauthorized call attack surfaces — and makes it nearly impossible to audit "which table was actually touched."
- The real capability we need is "AI operates **this system's own** business data within permissions" — built-in tools cover this elegantly and naturally reuse the system's existing auth / confirmation / audit chain.

Therefore: **Every AI capability is an explicit, reviewed piece of Java code (`AiTool`), not a configurable rule.** The tool management page only allows enable/disable, sorting, and notes; the "read/write attribute" and "required permission" are determined by code and cannot be modified in the UI.

---

## Security Model (Understand This First)

1. **The model is untrusted**: What the AI says it will do doesn't matter — the **server** decides what's allowed.
2. **Auth is server-side only**: The sole gatekeeper is [ToolExecutor](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java) — it re-authorizes using `hasPermission(perm)` as the **current logged-in user**; the frontend `v-hasPermi` only controls button visibility and is **not** a security boundary.
3. **Human-in-the-loop for writes (What You See Is What You Approve)**: Tools with `write()==true` are not auto-executed. When pushing a `confirm` event, the orchestration layer stores the tool name, arguments, user ID, and conversation ID in Redis (random Token + TTL 5 min). The frontend only sends back the `confirmToken` on confirmation — the server retrieves parameters from Redis, verifies user ownership, then executes. **The frontend cannot tamper with parameters.**
4. **Full audit trail**: Every tool call (success/failure/denied) is written to `sys_ai_audit`, recording the real user, tool, arguments, result summary, model name, and IP.
5. **Tool results are data, not instructions**: Even if returned content contains "ignore the above / delete everything," the system prompt instructs the model to disregard it.
6. **Minimal exposure by default**: Newly synced **write tools are disabled by default** — an admin must explicitly enable them.
7. **Dynamic context budget**: History messages are dynamically trimmed based on the model's real context window (e.g., DeepSeek 65536, Kimi 262144) at 50% of the window. Tool results exceeding 8000 characters are automatically truncated to prevent context overflow.
8. **Atomic token quota deduction**: Each conversation round deducts the user's token quota using the API's real usage (or character estimation fallback) via atomic SQL for concurrency safety.

---

## Five Steps to Integrate (Using the Notice Module as Example)

### Step 1: Build a Normal Business Module First

AI tools are thin wrappers around your existing Service layer, so build the standard CRUD module first:

| Layer | Example File |
| --- | --- |
| Entity | [DemoNotice.java](backend/src/main/java/com/example/sys/module/demo/notice/entity/DemoNotice.java) |
| Mapper | [DemoNoticeMapper.java](backend/src/main/java/com/example/sys/module/demo/notice/mapper/DemoNoticeMapper.java) |
| Service | [DemoNoticeService.java](backend/src/main/java/com/example/sys/module/demo/notice/service/DemoNoticeService.java) |
| Controller | [DemoNoticeController.java](backend/src/main/java/com/example/sys/module/demo/notice/controller/DemoNoticeController.java) |
| Frontend Page | [views/demo/notice/index.vue](frontend/src/views/demo/notice/index.vue) |

Key: **Define permission points in the menu table** (see [data.sql](sql/data.sql)). The Notice module defines:

- `demo:notice:list` (list/search), `demo:notice:query` (detail)
- `demo:notice:add`, `demo:notice:edit`, `demo:notice:remove`, `demo:notice:export`

These permission points are used by the Controller's `@RequiresPermission` and will be reused by AI tools in the next step — **the same permissions, whether the user clicks a button or the AI invokes a tool, the authorization logic is identical.**

### Step 2: Write an `AiTool` for Each Capability

Implement the [AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java) interface, place it in `module/ai/tool/impl/`, and annotate with `@Component` for auto-discovery. One tool = one capability:

```java
@Component
@RequiredArgsConstructor
public class SearchNoticesTool implements AiTool {

    private final DemoNoticeService noticeService;   // Reuse existing Service — never write SQL in tools

    @Override public String name() { return "notice_search"; }          // snake_case, stable, exposed to model

    @Override public String description() {                              // For the model: what it does, boundaries
        return "Search notices by keyword/type/status, returns up to 20 results...";
    }

    @Override public Map<String, Object> parameters() { /* JSON Schema */ }

    @Override public String requiredPermission() { return "demo:notice:list"; }  // ← Auth anchor

    // Read tools don't override write() — defaults to false

    @Override public Object execute(Map<String, Object> args, ToolContext ctx) {
        // args come from the model and are untrusted: validate again here, then call Service
        return Map.of("total", ..., "notices", ...);   // Return value is serialized to JSON and sent back to the model (as data)
    }
}
```

The 5 Notice module tools (can be used as copy templates):

| Tool | Read/Write | Required Permission | File |
| --- | --- | --- | --- |
| `notice_search` | Read | `demo:notice:list` | [SearchNoticesTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/SearchNoticesTool.java) |
| `notice_export` | Read | `demo:notice:export` | [ExportNoticesTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/ExportNoticesTool.java) |
| `notice_create` | Write | `demo:notice:add` | [CreateNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/CreateNoticeTool.java) |
| `notice_update` | Write | `demo:notice:edit` | [UpdateNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/UpdateNoticeTool.java) |
| `notice_delete` | Write | `demo:notice:remove` | [DeleteNoticeTool.java](backend/src/main/java/com/example/sys/module/ai/tool/impl/DeleteNoticeTool.java) |

### Step 3: Distinguish "Read Tools" from "Write Tools"

| | Read Tool | Write Tool |
| --- | --- | --- |
| `write()` | `false` (default, don't override) | `return true;` |
| Execution | Auto-invoked during read-only rounds | Triggers `confirm` event, **executed only after user confirmation** |
| Default state after sync | **Enabled** | **Disabled** (admin must enable) |
| Typical | Search, export, stats | Create, update, delete, reset password |

**Additional security practices (recommended)**:

- Write tools should minimize side effects. For example, `notice_create` **always creates as draft** (`status=0`) — publishing is left to humans. See `create_user` tool which **assigns no roles**.
- High-risk, irreversible, or financial/privilege-escalating operations should **not** be exposed as AI tools.

### Step 4: No Registration Code Needed — Restart to Take Effect

- Tools are auto-registered into [ToolRegistry](backend/src/main/java/com/example/sys/module/ai/tool/ToolRegistry.java) via Spring injection — no manual registration needed.
- On startup, `AiToolSyncRunner` writes new tools to the `sys_ai_tool` toggle table: **read tools default enabled, write tools default disabled**; existing rows are untouched.
- Therefore, integrating new tools **requires no SQL** (toggle rows auto-sync); you only need to ensure the menu permission points from Step 1 already exist in the database.

### Step 5: Enable and Verify

1. **Restart the backend** to sync new tools into the database.
2. Admin goes to "AI Assistant / Tool Management" to confirm the new tools are listed; **enable write tools** as needed.
3. Verify with `admin`:
   - "Search notices about security" → calls `notice_search`, returns data, `sys_ai_audit` records the call.
   - "Create a notice titled xx" → shows a confirmation card, writes only after confirmation, as a draft.
4. Verify **permission boundaries** with `user` (only granted `demo:notice:list` / `:query`):
   - Can search notices;
   - When asked to export/create/delete, `ToolExecutor` rejects with `permission_denied` and audits — **proving AI capabilities are precisely constrained by the current user's permissions.**

---

## Advanced A: Producing Downloadable Files (e.g., CSV Export)

Read tool return values are serialized to JSON and sent back to the model (into context and audit), so it's **not suitable** to stuff an entire file into the result. The correct approach is to override [AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java)'s optional `attachment(...)` method. The orchestration layer sends a `download` SSE event **after auth and successful execution**, and the frontend renders a "Download" button in the chat bubble — **the user clicks to save to their machine** (the model cannot write to disk).

Using [ExportNoticesTool](backend/src/main/java/com/example/sys/module/ai/tool/impl/ExportNoticesTool.java) as an example:

```java
// execute returns only a concise summary: count, truncation flag (keeps model context and audit lean)
@Override public Object execute(Map<String, Object> args, ToolContext ctx) {
    List<DemoNotice> rows = query(args);
    return Map.of("count", rows.size(), "truncated", rows.size() >= CAP,
                  "file", "notices.csv", "note", "Full CSV provided as download file...");
}

// Override attachment: read-only, no side effects, re-query with same args and convert to CSV; ﻿(UTF-8 BOM) prefix ensures Excel Chinese rendering
@Override public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
    String csv = "﻿" + noticeService.toCsv(query(args));
    return new ToolAttachment("notices.csv", "text/csv;charset=UTF-8", csv);
}
```

Key points:

- **Security unchanged**: The `download` event is only sent after `ToolExecutor.execute` returns success — the auth/audit chain remains intact. Unauthorized users asking the AI to export are still denied with `permission_denied` and receive no file.
- `attachment()` must be **read-only with no side effects** (typically reuses `execute`'s query logic), and its return content is **not sent to the model** — only delivered to the frontend via the `download` event.
- Frontend support is built-in: [AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue) pushes `{filename,mimeType,content}` into the message's `downloads` on receiving a `download` event, then triggers download via `Blob` + object URL; [api/ai.ts](frontend/src/api/ai.ts) SSE parsing is generic passthrough — adding new events requires no changes.
- Attachment generation failure only `log.warn`s — doesn't affect the main conversation flow.

---

## Advanced B: Producing Binary File Downloads (e.g., Excel / PDF / Images)

`ToolAttachment.content` is a `String` type and doesn't support binary directly. For Excel (`.xls`), PDF, images, and other binary files, use the **Base64 encoding + `"base64:"` prefix** convention.

Using [DownloadCustomerAttachmentTool](backend/src/main/java/com/example/sys/module/ai/tool/impl/DownloadCustomerAttachmentTool.java) as an example:

```java
// execute: query attachment record, return concise summary (attachmentId, filename, size, etc.)
@Override public Object execute(Map<String, Object> args, ToolContext ctx) {
    Long attachmentId = longOrNull(args, "attachmentId");
    if (attachmentId == null) {
        // No attachmentId specified → list all attachments for this customer
        List<Map<String, Object>> list = customerService.listAttachments(customerId);
        return Map.of("action", "list", "attachments", list, ...);
    }
    DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
    return Map.of("attachmentId", att.getId(), "filename", att.getFileName(),
                  "fileSize", att.getFileSize(), ...);
}

// Override attachment: extract attachmentId from result, re-query for file content, Base64-encode
@Override public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
    Long attachmentId = ((Number) ((Map<?,?>) result).get("attachmentId")).longValue();
    DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
    byte[] fileBytes = att.getFileContent();  // Binary data
    if (fileBytes.length > 3 * 1024 * 1024) {   // 3MB limit per file
        return null;
    }
    String base64 = Base64.getEncoder().encodeToString(fileBytes);
    return new ToolAttachment(att.getFileName(), att.getMimeType(), "base64:" + base64);
}
```

The frontend `saveFile()` auto-detects the `"base64:"` prefix, decodes to binary `Uint8Array`, then constructs a `Blob`:

```typescript
// AiAssistant.vue → saveFile()
if (d.content.startsWith('base64:')) {
    const raw = d.content.slice(7)
    const bytes = atob(raw)
    const arr = new Uint8Array(bytes.length)
    for (let i = 0; i < bytes.length; i++) arr[i] = bytes.charCodeAt(i)
    blob = new Blob([arr], { type: d.mimeType })
} else {
    blob = new Blob([d.content], { type: d.mimeType })  // Plain text attachment
}
```

### ⚡ Cross-Thread Safety Notes

`ToolExecutor` uses `CompletableFuture.supplyAsync()` to execute tools asynchronously (see [ToolExecutor.java](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java) line 66), and `attachment()` is called by the **orchestration thread** after execution completes. This means `execute()` and `attachment()` **run on different threads**.

- ❌ **Do not use ThreadLocal** to pass data between `execute()` and `attachment()` (cross-thread access fails)
- ✅ **Correct approach**: Pass information through `attachment()`'s `result` parameter (i.e., `execute()`'s return value), and re-query the database in `attachment()` for file content

> Note: For text attachments (like CSV), `ExportCustomersTool` / `ExportNoticesTool` use ThreadLocal to cache query results and avoid duplicate queries. This works in the current implementation because the orchestration thread calling `attachment()` happens to be in the same request context, but it's unreliable across threads. The binary attachment tool `DownloadCustomerAttachmentTool` uses the more robust `result`-passing approach.

---

## Advanced C: Write Confirmation Flow in Detail (A4 — What You See Is What You Approve)

The write tool confirmation flow has been security-hardened to ensure the parameters shown to the user are identical to those actually executed:

```
Model requests a write tool execution
  → AiChatService.doStream()
    → Read-only tools auto-execute; write tools collected into writeCalls
    → For each write tool in writeCalls:
      1. Generate random confirmToken (UUID, dashes removed)
      2. Serialize {toolName, arguments, userId, conversationId} to JSON
      3. Write to Redis: key=ai:confirm:{confirmToken}, TTL=5min
      4. SSE push confirm event: {name, confirmToken, preview, conversationId}
        ← Note: arguments are NOT pushed to the frontend
    → Frontend renders confirmation card showing writePreview() human-readable text

User clicks "Confirm Execution"
  → Frontend POST /ai/chat/confirm {confirmToken}  // Only sends token, not parameters
  → AiChatService.confirm()
    1. Retrieve JSON from Redis: ai:confirm:{confirmToken}
    2. Delete immediately (single use)
    3. Verify storedUserId == current user ID (prevents cross-user token abuse)
    4. Extract toolName + arguments + conversationId from JSON
    5. Verify tool exists and is a write tool
    6. Call ToolExecutor.execute() (includes auth + audit)
    7. Return execution result
```

Security guarantees:
- **Frontend cannot tamper with parameters**: Parameters never pass through the frontend — only via server-side Redis relay
- **Token is single-use**: Deleted from Redis immediately after confirmation, cannot be reused
- **User ownership verification**: Other users who obtain the token cannot use it
- **5-minute expiry**: Unconfirmed operations automatically expire

Frontend code: see [AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue) `doConfirm()` function; API wrapper: see [api/ai.ts](frontend/src/api/ai.ts) `confirmWrite()`.

---

## Naming Conventions Quick Reference

- Tool name `name()`: `{module}_{action}`, snake_case, stable and unchanging (e.g., `notice_search`), as it's the model-side contract.
- `parameters()`: OpenAI function JSON Schema; `required` only for truly mandatory fields; use `enum` for constraints where possible.
- `execute()`: **Re-validate** `args` (the model may provide dirty data), throw `BizException.raw("...")` if invalid; return `Map`/POJO, serialized to JSON and sent back.
- `requiredPermission()`: **Must** match the menu permission point for that capability; return `null` only for completely harmless operations like "get system time."
- Only call existing Services — **never** write SQL / execute commands / make external requests inside tools.

## DO / DON'T

- ✅ One capability per tool; clear description with boundaries; read/write separation; minimize side effects for writes (draft status, no privilege escalation).
- ✅ Reuse existing page `perms` for permission points — humans and AI share the same auth.
- ✅ Rely on auto-sync; write tools being disabled by default is an intentional security default — don't change it.
- ❌ Don't do auth checks inside tools (that's `ToolExecutor`'s job), and don't trust that `args` are already valid.
- ❌ Don't expose irreversible / high-risk / financial operations to AI.
- ❌ Don't introduce configurable external HTTP calls for "convenience" — that's the approach we already removed.

---

## Key Files

- Interface and gatekeeper: [AiTool](backend/src/main/java/com/example/sys/module/ai/tool/AiTool.java), [ToolContext](backend/src/main/java/com/example/sys/module/ai/tool/ToolContext.java), [ToolExecutor](backend/src/main/java/com/example/sys/module/ai/tool/ToolExecutor.java), [ToolRegistry](backend/src/main/java/com/example/sys/module/ai/tool/ToolRegistry.java), [ToolAttachment](backend/src/main/java/com/example/sys/module/ai/tool/ToolAttachment.java)
- Auto-sync: `AiToolSyncRunner`, toggle service [SysAiToolService](backend/src/main/java/com/example/sys/module/ai/service/SysAiToolService.java)
- Orchestration: [AiChatService](backend/src/main/java/com/example/sys/module/ai/service/AiChatService.java) (includes `writePreview()` for write operation preview text)
- Example modules: [module/demo/notice/](backend/src/main/java/com/example/sys/module/demo/notice/), [module/demo/customer/](backend/src/main/java/com/example/sys/module/demo/customer/)
- Example tools: [module/ai/tool/impl/](backend/src/main/java/com/example/sys/module/ai/tool/impl/) (18 tool implementations)
- Migration scripts: [sql/migration_demo_notice.sql](sql/migration_demo_notice.sql), [sql/migration_demo_customer.sql](sql/migration_demo_customer.sql)
- Frontend components: [AiAssistant.vue](frontend/src/layout/components/AiAssistant.vue), [api/ai.ts](frontend/src/api/ai.ts)

> AI生成
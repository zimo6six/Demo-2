# /self-heal — Self-healing 故障自动诊断与修复

> **Demo 3 核心命令** · 执行系统自愈诊断与修复流程
>
> 使用方式：在 Claude Code 中输入 `/self-heal` 即可启动

---

## 步骤 1：健康检查

调用以下端点，记录响应状态码和延迟（ms）：

```
GET http://localhost:8080/transfer/health
GET http://localhost:8080/account/query/ACC001
GET http://localhost:8080/account/query/ACC999
GET http://localhost:8080/system/metrics
POST http://localhost:8080/transfer  {"fromAccountId":"ACC001","toAccountId":"ACC002","amount":1000}
```

将结果整理为表格：

| 端点 | 状态码 | 延迟(ms) | 是否异常 |
|------|--------|---------|---------|
| ...  | ...    | ...     | ...     |

**判断标准**：
- 状态码 ≠ 200/201/202 → 标记为 ❌ 异常
- 延迟 > 3000ms → 标记为 ⚠️ 慢响应
- `memoryUsageRate` > 80% → 标记为 ⚠️ 内存预警

---

## 步骤 2：日志分析

读取 `bank-service-buggy/logs/error.log` 最近 **200 行**，执行以下分析：

1. **异常分类**：提取所有 Exception 类型，统计每种出现次数
2. **堆栈关联**：将每个异常与触发它的代码文件和行号关联
3. **时间线还原**：按时间戳排序，还原故障发生顺序
4. **去重归因**：合并同类异常，提炼核心根因

输出格式：

```
异常清单：
  1. SQLTransientConnectionException × N 次 → 连接池耗尽
  2. NoSuchElementException × N 次 → Optional.get() 未检查空值
  3. OutOfMemoryError × N 次 → 堆内存耗尽
```

---

## 步骤 3：根因分析

将步骤 1 的健康检查结果与步骤 2 的异常分析交叉比对，定位根本原因。

对每个根因说明：
- **位置**（文件名 + 行号）
- **触发条件**（什么情况下会触发）
- **影响范围**（哪些接口/功能受影响）
- **严重程度**（服务中断 / 性能下降 / 潜在风险）

---

## 步骤 4：生成修复方案

对每个根因生成具体修复内容：

### Bug 1 — 连接池瓶颈
- **文件**：`bank-service-buggy/src/main/resources/application.yml`
- **修复**：将 `maximum-pool-size: 1` 改为 `maximum-pool-size: 20`
- **风险等级**：🟢 低风险（配置修改，无业务逻辑变更）

### Bug 2 — 空指针异常
- **文件**：`bank-service-buggy/src/main/java/com/bank/service/TransferService.java`
- **修复**：在 `Optional.get()` 前添加 `isEmpty()` 检查，缺失时返回明确错误信息
- **风险等级**：🟡 中等风险（业务代码修改，需审批）

### Bug 3 — 内存泄漏
- **文件**：`bank-service-buggy/src/main/java/com/bank/service/TransactionLogger.java`
- **修复**：将 `ArrayList` 替换为有界 `ArrayDeque`，恢复 `evictOldRecords()` 清理逻辑
- **风险等级**：🟡 中等风险（业务代码修改，需审批）

---

## 步骤 5：权限审批

按以下权限策略处理每个修复方案：

| 修复类型 | 权限策略 | 处理方式 |
|---------|---------|---------|
| 配置文件修改（.yml / .properties） | 🟢 **自动放行** | 无需审批，直接执行 |
| 业务代码修改（.java） | 🟡 **需人工审批** | 展示 diff，等待用户输入 Y/N |
| 数据库操作（DDL / DML） | 🔴 **禁止自动执行** | 仅给出 SQL 建议，由 DBA 手动执行 |

**审批展示格式**：
```
⚠️  权限审批请求

修复 Bug 2 需要修改业务代码：
文件：bank-service-buggy/src/main/java/com/bank/service/TransferService.java

差异（diff）：
- Account fromAccount = fromOpt.get();
+ if (fromOpt.isEmpty()) {
+     return fail(result, "转出账户不存在或已被冻结: " + request.getFromAccountId());
+ }
+ Account fromAccount = fromOpt.get();

是否授权执行？[Y/N]
```

---

## 步骤 6：执行修复

按审批结果依次执行：

1. Bug 1（配置修改）→ **自动执行**，直接修改 application.yml
2. Bug 2（代码修改）→ 用户审批 Y 后执行
3. Bug 3（代码修改）→ 用户审批 Y 后执行

每修复一个 Bug 后立即运行相关测试：
- Bug 1 修复后：重新调用 `/transfer/health`，确认连接池恢复
- Bug 2 修复后：调用 `GET /account/query/ACC999`，确认返回 404 而非 500
- Bug 3 修复后：调用 `/system/metrics`，确认内存使用率稳定

---

## 步骤 7：验证 & 生成修复报告

### 验证清单
- [ ] `GET /transfer/health` 返回 `{"status": "UP"}`
- [ ] `GET /account/query/ACC001` 返回 200（存在账户）
- [ ] `GET /account/query/ACC999` 返回 404（账户不存在，非 500）
- [ ] `POST /transfer` 正常完成
- [ ] `GET /system/metrics` 内存使用率 < 50%（稳定不上升）

### 修复报告结构

生成 `bank-service-buggy/SELF_HEAL_REPORT.md`，包含以下章节：

```markdown
# Self-healing 修复报告

## 故障概述
- 发现时间：
- 修复完成时间：
- 影响端点：
- 总计修复 Bug 数：

## Bug 1：连接池瓶颈
### 根因
### 修复内容（diff）
### 验证结果

## Bug 2：空指针异常
### 根因
### 修复内容（diff）
### 验证结果

## Bug 3：内存泄漏
### 根因
### 修复内容（diff）
### 验证结果

## 预防建议
1. 连接池配置应纳入运维配置管控，禁止低于 10
2. 所有 Optional.get() 调用需在 CI 中静态检查
3. 有状态缓存必须设置上限并定期清理

## 修复耗时对比
| 方式 | 耗时 |
|------|------|
| 传统人工处理 | ~2.5 小时 |
| Self-healing（AI辅助） | ~5 分钟 |
```

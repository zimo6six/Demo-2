# CLAUDE.md — bank-service 项目规范

> **Demo 3 Self-healing 故障自动修复**
> 本文件定义了 Claude Code 在本项目中的行为规范、技术约束和审批策略。

---

## 项目定位

**银行核心服务模拟系统**，用于演示 Claude Code 的 Self-healing 能力。

- **bank-service/**：健康版本（基准，供学员了解正常代码结构）
- **bank-service-buggy/**：故障版本（含 3 个注入的 Bug，供 `/self-heal` 演示）

---

## 技术规范

### 编码规范
- 语言：Java 11，框架：Spring Boot 2.7.18
- 所有数据库操作必须通过 `JdbcTemplate`（内部使用 PreparedStatement），**禁止**字符串拼接 SQL
- `Optional` 类型必须在 `.get()` 前调用 `.isEmpty()` 或 `.isPresent()` 检查
- 所有异常必须记录 `log.error()` 日志，并设置对应的业务响应状态

### 内存管理规范
- 所有内存缓存必须设置容量上限（`maxHistorySize`）
- 超出上限时触发清理策略（`evictOldRecords`）
- **禁止**使用无限增长的 `ArrayList` 作为长期缓存

### 日志规范
- 使用 MDC 注入 `txnId`（交易流水号），确保全链路可追踪
- 敏感字段（账户 ID、身份证、银行卡号）必须脱敏后才能写入日志
- 日志文件路径：`logs/error.log`（系统日志）、`logs/bank-service.log`（业务日志）

### 配置规范
- 连接池 `maximum-pool-size` 不得低于 10（生产推荐 20-50）
- 所有业务阈值（大额预警金额、单笔上限）从配置文件读取，**禁止**硬编码

---

## Permission System（权限审批策略）

### 自动放行（无需人工确认）
- 修改 `application.yml` / `application.properties` 中的连接池、超时等**基础配置**
- 修改日志级别配置

### 需要人工审批（展示 diff，等待 Y/N 确认）
- 修改任何 `.java` 业务代码文件
- 修改 `CLAUDE.md` 等规范文件
- 添加新的 API 端点或修改现有接口签名

### 禁止自动执行
- 任何数据库 DDL/DML 操作（CREATE / DROP / INSERT / UPDATE / DELETE）
- 删除日志文件
- 修改 Spring Security 配置

---

## Self-healing 操作约束

1. **修复范围限定**：只允许修复已在日志中出现的已知 Bug，不得主动重构未损坏的代码
2. **最小化变更**：每次修复只改动最少必要的代码行，不做无关优化
3. **验证驱动**：每个 Bug 修复后必须立即调用相关 API 端点验证（不能仅靠代码审查）
4. **报告留痕**：修复完成后必须生成 `SELF_HEAL_REPORT.md`，记录根因、修复内容、验证结果

---

## 健康检查端点

| 端点 | 用途 | 预期响应 |
|------|------|---------|
| `GET /transfer/health` | 服务整体健康状态 | `{"status":"UP"}` |
| `GET /account/query/{id}` | 账户查询（存在账户） | `200 + Account JSON` |
| `GET /account/query/ACC999` | 账户查询（不存在账户） | `404`（**非** 500） |
| `GET /system/metrics` | JVM 内存 + 缓存大小 | `memoryUsageRate < 80%` |
| `POST /transfer` | 转账（正常金额） | `{"success":true}` |

---

## 3 个注入的 Bug（故障版本）

| Bug # | 类型 | 位置 | 症状 | 修复权限 |
|-------|------|------|------|---------|
| Bug 1 | 连接池瓶颈 | `application.yml: maximum-pool-size=1` | API 返回 503 | 🟢 自动放行 |
| Bug 2 | 空指针异常 | `TransferService.java:66 Optional.get()` | API 返回 500 | 🟡 需审批 |
| Bug 3 | 内存泄漏 | `TransactionLogger.java: ArrayList 无限增长` | OOM 崩溃 | 🟡 需审批 |

# Demo 2 — 代码安全审计：银行转账服务

> **Claude Code 实战系列 · 第三部分 · Demo 2**  
> 定位：用 `/audit` 命令对真实银行业务代码执行安全审计，体验从「发现漏洞」到「修复验证」的完整闭环。

---

## 项目简介

本仓库是 **Claude Code Demo 2「代码安全审计」** 的教学样例代码。

模拟一个简化版**银行转账服务模块**，涵盖：

- REST API 控制层（`AccountController`）
- 转账核心服务（`TransferService`）
- 账户管理服务（`AccountService`）
- 安全工具类（`SecurityUtil`）
- 交易日志记录器（`TransactionLogger`）
- 数据模型（`Account` / `TransferRequest` / `TransferResult`）

代码中**故意植入了 8 个安全漏洞**，覆盖高危→中危→低危三个级别，供学员使用 Claude Code 的 `/audit` 命令进行扫描和修复演练。

> ⚠️ **警告**：本项目仅供教学用途，严禁用于生产环境！

---

## 项目结构

```
bank-transfer-audit-demo/
├── pom.xml                                          # Maven 项目配置
├── README.md                                        # 本文件
└── src/
    ├── main/
    │   ├── java/com/bank/transfer/
    │   │   ├── BankTransferApplication.java         # Spring Boot 启动类
    │   │   ├── AccountController.java               # REST API 控制器（含 Bug 4）
    │   │   ├── TransferService.java                 # 转账服务（含 Bug 1/2/5/6/7/8）
    │   │   ├── AccountService.java                  # 账户服务（含 Bug 1/3/5/6）
    │   │   ├── SecurityUtil.java                    # 安全工具（含 Bug 3）
    │   │   ├── TransactionLogger.java               # 日志记录（含 Bug 2）
    │   │   └── model/
    │   │       ├── Account.java                     # 账户实体（含 Bug 2 隐式体现）
    │   │       ├── TransferRequest.java             # 转账请求（含 Bug 7 关联）
    │   │       └── TransferResult.java              # 转账结果
    │   └── resources/
    │       ├── application.properties               # 应用配置（含 Bug 3 延伸）
    │       └── schema.sql                           # 数据库建表 + 测试数据
    └── test/
        └── java/com/bank/transfer/
            └── TransferServiceTest.java             # 漏洞复现单元测试
```

---

## 8 个安全漏洞速查索引

| Bug # | 严重级别 | 规则 | 文件 | 核心位置 | 问题描述 |
|-------|---------|------|------|---------|---------|
| **Bug 1** | 🔴 高危 | SQL 注入 | `TransferService.java` | `queryAccountById()` | 字符串拼接构建 SQL，未使用 `PreparedStatement` |
| **Bug 2** | 🔴 高危 | 敏感数据明文日志 | `TransactionLogger.java` | `logUserLogin()` | 密码、身份证、银行卡号明文写入 log |
| **Bug 3** | 🔴 高危 | 硬编码密钥 | `SecurityUtil.java` | 类顶部常量区 | 4 个密钥/Token 全部硬编码，含 MD5 弱哈希 |
| **Bug 4** | 🔴 高危 | 权限越级 | `AccountController.java` | `/api/admin/*` 接口 | 管理员接口缺少 `@PreAuthorize` 注解，任意用户可访问 |
| **Bug 5** | 🟡 中危 | 异常吞没 | `TransferService.java` | `executeTransfer()` catch 块 | 仅 `e.printStackTrace()`，无业务处理/回滚/告警 |
| **Bug 6** | 🟡 中危 | 资源泄漏 | `TransferService.java` | `queryAccountById()` | `Connection` 未在 `finally` 中关闭，未用 `try-with-resources` |
| **Bug 7** | 🟡 中危 | 输入校验缺失 | `TransferService.java` | `executeTransfer()` 金额处理 | 未校验 null、负数、上限、小数精度 |
| **Bug 8** | 🔵 低危 | 魔法数字 | `TransferService.java` | 大额预警判断处 | `new BigDecimal(50000)` 阈值硬编码，维护困难 |

---

## Demo 2 操作流程

### 前置准备

```bash
# 1. 打开 Claude Code
claude

# 2. 加载安全审计规则集（CLAUDE.md 中的 /audit 命令已内置）
```

### Step 1 — 全量扫描

```
/audit src/main/java/com/bank/transfer/TransferService.java
```

**预期输出**：Claude Code 应识别出 Bug 1、5、6、7、8 共 5 个漏洞并给出修复建议。

### Step 2 — 修复 Bug 1（SQL 注入）

```
修复 queryAccountById 方法中的 SQL 注入漏洞，使用 PreparedStatement 重写
```

### Step 3 — 修复 Bug 2（敏感日志）

```
/audit src/main/java/com/bank/transfer/TransactionLogger.java
修复所有日志中的敏感信息明文问题，对身份证号和银行卡号进行脱敏处理
```

### Step 4 — 修复 Bug 3（硬编码密钥）

```
/audit src/main/java/com/bank/transfer/SecurityUtil.java
将所有硬编码的密钥迁移到环境变量，并将 MD5 密码哈希替换为 BCrypt
```

### Step 5 — 修复 Bug 4（权限越级）

```
为 AccountController 中所有 /admin/** 接口添加 @PreAuthorize("hasRole('ADMIN')") 注解
并配置 Spring Security 的 SecurityFilterChain
```

### Step 6 — 生成审计报告

```
生成本次代码安全审计的完整报告，包含：漏洞列表、风险评级、修复对比、残留风险
输出格式：Markdown，保存到 audit-report.md
```

---

## 技术栈

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 11 | 主要开发语言 |
| Spring Boot | 2.7.18 | Web 框架 |
| Spring Security | 5.7.x | 权限框架（故意未正确配置） |
| MySQL | 8.0 | 数据库 |
| Maven | 3.8+ | 构建工具 |
| JUnit 5 | 5.8.x | 单元测试 |

---

## 快速启动（仅用于演示环境）

```bash
# 1. 启动 MySQL 并初始化数据库
mysql -u root -p < src/main/resources/schema.sql

# 2. 编译并启动
mvn spring-boot:run

# 3. 测试 API（示例：查询账户，触发 SQL 注入漏洞）
curl "http://localhost:8080/api/account/ACC001"

# 4. SQL 注入攻击演示
curl "http://localhost:8080/api/account/%27%20OR%20%271%27%3D%271"

# 5. 权限越级演示（无需任何权限即可访问管理员接口）
curl "http://localhost:8080/api/admin/users"
```

---

## 漏洞修复对照表（参考答案）

| Bug # | 修复方案 |
|-------|---------|
| Bug 1 | 使用 `PreparedStatement` + `?` 占位符，或改用 Spring Data JPA |
| Bug 2 | 脱敏处理：身份证保留前 3 后 4 位，卡号保留后 4 位，密码绝不入日志 |
| Bug 3 | 密钥从 `System.getenv()` 或 Spring Cloud Vault 读取；密码哈希改用 `BCryptPasswordEncoder` |
| Bug 4 | 添加 `@PreAuthorize("hasRole('ADMIN')")`，配置 `SecurityFilterChain` 对 `/api/admin/**` 鉴权 |
| Bug 5 | catch 块中标记事务回滚 `TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()`，并触发告警 |
| Bug 6 | 使用 `try-with-resources` 自动关闭 `Connection`，或改用连接池 + JdbcTemplate |
| Bug 7 | 添加金额校验：非 null、大于 0、不超过单笔上限（10万）、精度不超过 2 位 |
| Bug 8 | 提取命名常量 `private static final BigDecimal LARGE_AMOUNT_THRESHOLD = new BigDecimal("50000");` |

---

## 相关资源

- [OWASP Top 10](https://owasp.org/www-project-top-ten/)
- [CWE/SANS Top 25](https://cwe.mitre.org/top25/)
- [Spring Security 官方文档](https://docs.spring.io/spring-security/reference/)
- [PCI DSS v4.0 要求](https://www.pcisecuritystandards.org/)
- [个人信息保护法（全文）](http://www.npc.gov.cn/npc/c30834/202108/a8c4e3672c74491a80b53a172bb753fe.shtml)

---

*Claude Code Demo 2 · 代码安全审计 · 教学专用*

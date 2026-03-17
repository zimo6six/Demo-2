# Demo 3 — Self-healing 故障自动修复

> **Claude Code 实战系列 · 第三部分 · Demo 3**  
> 定位：用 Custom Command `/self-heal` 实现 7×24 银行服务故障自动诊断与修复，体验 **AI 驱动运维闭环**。

---

## 项目结构

```
Demo-3/
├── bank-service/                          ← ✅ 健康版本（基准）
│   ├── CLAUDE.md                          # 项目规范 + Permission System 策略
│   ├── pom.xml
│   ├── .claude/commands/self-heal.md      # /self-heal 命令定义（7 步流程）
│   └── src/
│       ├── main/java/com/bank/service/
│       │   ├── BankServiceApplication.java
│       │   ├── BankController.java        # REST API（健康检查/转账/账户查询）
│       │   ├── TransferService.java       # 转账核心（null安全/金额校验/规范异常）
│       │   ├── AccountService.java        # 账户查询（JdbcTemplate/Optional）
│       │   ├── TransactionLogger.java     # 日志记录（有界队列/脱敏输出）
│       │   └── model/
│       ├── main/resources/
│       │   ├── application.yml            # 连接池 maxPoolSize=20（健康配置）
│       │   └── schema.sql                 # 建表 + 10账户 + 20笔交易数据
│       └── test/
│           └── TransferServiceTest.java   # 15 个测试用例（含 Bug2/Bug3 修复验证）
│
└── bank-service-buggy/                    ← 🔴 故障版本（含 3 个注入的 Bug）
    ├── pom.xml
    ├── logs/error.log                     # 模拟生产错误日志（/self-heal 分析入口）
    └── src/
        ├── main/java/com/bank/service/
        │   ├── BankServiceApplication.java
        │   ├── BankController.java
        │   ├── TransferService.java       # ❌ Bug2: Optional.get() 未检查空值
        │   ├── AccountService.java        # Bug1 在此触发连接超时
        │   ├── TransactionLogger.java     # ❌ Bug3: ArrayList 无限增长
        │   └── model/
        └── main/resources/
            └── application.yml            # ❌ Bug1: maximum-pool-size=1
```

---

## 3 个注入的故障

| Bug # | 类型 | 位置 | 症状 | 修复权限 |
|-------|------|------|------|---------|
| **Bug 1** | 🔴 连接池瓶颈 | `application.yml: maximum-pool-size=1` | API 大量返回 503 | 🟢 配置修改，自动放行 |
| **Bug 2** | 🔴 空指针异常 | `TransferService.java:66 Optional.get()` | 特定账户查询返回 500 | 🟡 代码修改，需人工审批 |
| **Bug 3** | 🔴 内存泄漏 | `TransactionLogger.java: ArrayList 无限增长` | 内存持续上升→OOM崩溃 | 🟡 代码修改，需人工审批 |

---

## Demo 3 操作流程（40 min）

### Step ① 认识项目（3 min）

```bash
# 查看健康版代码结构
ls bank-service/src/main/java/com/bank/service/

# 了解健康版 TransactionLogger（有界队列设计）
cat bank-service/src/main/java/com/bank/service/TransactionLogger.java
```

### Step ② 注入 3 个 Bug（5 min）

故障版本已预置于 `bank-service-buggy/`，可直接使用。  
也可以用以下提示词引导 Claude Code 手动注入（对比学习）：

```
请按以下指引在 bank-service/ 代码中注入 3 个故障：

Bug 1: 在 application.yml 中将 maximum-pool-size 改为 1
Bug 2: 在 TransferService.java 中，删除 Optional.isEmpty() 检查，直接调用 .get()
Bug 3: 在 TransactionLogger.java 中，将 ArrayDeque 改回 ArrayList，删除 evictOldRecords() 调用
```

### Step ③ 触发 Self-healing（7 min）

```bash
# 在 bank-service-buggy/ 目录下执行
cd bank-service-buggy/
/self-heal
```

### Step ④ 观察全过程 + 审批（7 min）

Claude Code 将依次执行：
1. 健康检查 → 发现 503/500/OOM
2. 读取 `logs/error.log` → 识别 3 类异常
3. 根因分析 → 定位到具体文件和行号
4. 生成修复方案 → **展示 diff**
5. 权限审批请求 → Bug1 自动放行；Bug2/Bug3 等待 **Y/N**
6. 执行修复 → 运行测试验证
7. 生成 `SELF_HEAL_REPORT.md`

### Step ⑤ 验证修复结果（3 min）

运行健康版测试套件（15 个用例）：
```bash
cd bank-service/
mvn test
```

**全部通过 = 修复成功** ✅

---

## Permission System 策略

| 操作类型 | 权限策略 | 说明 |
|---------|---------|------|
| 修改 `.yml`/`.properties` | 🟢 **自动放行** | 配置变更风险低 |
| 修改 `.java` 业务代码 | 🟡 **需人工审批** | 展示 diff，等待 Y/N |
| 数据库 DDL/DML | 🔴 **禁止自动执行** | 仅给出建议 |

---

## 健康检查端点

| 端点 | 预期状态（健康） | 故障状态 |
|------|----------------|---------|
| `GET /transfer/health` | 200 `{"status":"UP"}` | 503 |
| `GET /account/query/ACC001` | 200 + 账户 JSON | 503（Bug1）|
| `GET /account/query/ACC999` | 404 | 500（Bug2）|
| `GET /system/metrics` | `memoryUsageRate < 50%` | 持续上升→崩溃（Bug3）|

---

## 技术栈

| 技术 | 版本 |
|------|------|
| Java | 11 |
| Spring Boot | 2.7.18 |
| Spring JDBC | 5.3.x |
| HikariCP | 4.0.x |
| MySQL | 8.0 |
| JUnit 5 + Mockito | 5.8.x |

---

## Self-healing 效果对比

| 指标 | 传统人工处理 | Claude Code Self-healing |
|------|------------|--------------------------|
| 故障发现到修复 | ~2.5 小时 | ~5 分钟 |
| 需要叫醒值班 | 是 | 否（自动诊断）|
| 修复全程留痕 | 靠人工记录 | 自动生成报告 |
| 重复故障复现 | 高概率 | 自动补充防护措施 |

---

*Claude Code Demo 3 · Self-healing 故障自动修复 · 教学专用*

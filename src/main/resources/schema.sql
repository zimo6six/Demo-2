-- ============================================================
-- Claude Code Demo 2：代码安全审计 - 数据库初始化脚本
-- 数据库：bankdb
-- ============================================================

CREATE DATABASE IF NOT EXISTS bankdb DEFAULT CHARACTER SET utf8mb4;
USE bankdb;

-- ------------------------------------------------------------
-- 账户表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS accounts (
    id          VARCHAR(32)    NOT NULL COMMENT '账户ID',
    name        VARCHAR(64)    NOT NULL COMMENT '账户持有人姓名',
    balance     DECIMAL(18,2)  NOT NULL DEFAULT 0.00 COMMENT '账户余额',
    id_card     VARCHAR(18)    NOT NULL COMMENT '身份证号',
    phone       VARCHAR(11)    NOT NULL COMMENT '手机号',
    card_number VARCHAR(19)    NOT NULL COMMENT '银行卡号（格式：XXXX XXXX XXXX XXXX）',
    status      VARCHAR(10)    NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/FROZEN/CLOSED',
    created_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_card_number (card_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行账户表';

-- ------------------------------------------------------------
-- 交易流水表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS transactions (
    id           VARCHAR(32)    NOT NULL COMMENT '交易流水号',
    from_account VARCHAR(32)    NOT NULL COMMENT '转出账户ID',
    to_account   VARCHAR(32)    NOT NULL COMMENT '转入账户ID',
    amount       DECIMAL(18,2)  NOT NULL COMMENT '转账金额',
    status       VARCHAR(10)    NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FAILED/PENDING',
    remark       VARCHAR(256)   DEFAULT NULL COMMENT '转账备注',
    channel      VARCHAR(10)    DEFAULT 'WEB' COMMENT '渠道：WEB/APP/API',
    created_at   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_from_account (from_account),
    KEY idx_to_account   (to_account),
    KEY idx_created_at   (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易流水表';

-- ------------------------------------------------------------
-- 初始化测试数据（10 个账户）
-- ⚠️  包含模拟的身份证号、手机号、银行卡号，均为虚构数据
-- ------------------------------------------------------------
INSERT INTO accounts (id, name, balance, id_card, phone, card_number, status) VALUES
('ACC001', '张伟',   158000.00, '110101199003071234', '13800000001', '6222 0200 1234 5678', 'ACTIVE'),
('ACC002', '李芳',    42500.50, '310101198507152345', '13900000002', '6222 0200 2345 6789', 'ACTIVE'),
('ACC003', '王磊',   320000.00, '440101197612083456', '13700000003', '6222 0200 3456 7890', 'ACTIVE'),
('ACC004', '赵丽',    18700.80, '330101200101094567', '13600000004', '6222 0200 4567 8901', 'ACTIVE'),
('ACC005', '陈军',  1200000.00, '510101198809225678', '13500000005', '6222 0200 5678 9012', 'ACTIVE'),
('ACC006', '刘洋',     5000.00, '120101199412306789', '13400000006', '6222 0200 6789 0123', 'FROZEN'),
('ACC007', '杨慧',    88800.00, '610101196703177890', '13300000007', '6222 0200 7890 1234', 'ACTIVE'),
('ACC008', '黄鑫',   276000.00, '420101199105288901', '13200000008', '6222 0200 8901 2345', 'ACTIVE'),
('ACC009', '周玉',    33200.00, '350101198803199012', '13100000009', '6222 0200 9012 3456', 'ACTIVE'),
('ACC010', '吴峰',   500000.00, '210101197509150123', '13000000010', '6222 0200 0123 4567', 'ACTIVE');

-- ------------------------------------------------------------
-- 初始化测试交易记录（20 笔）
-- ------------------------------------------------------------
INSERT INTO transactions (id, from_account, to_account, amount, status, remark, channel) VALUES
('TXN20240101001', 'ACC001', 'ACC002',   1000.00, 'SUCCESS', '生活费',     'APP'),
('TXN20240101002', 'ACC003', 'ACC001',   5000.00, 'SUCCESS', '还款',       'WEB'),
('TXN20240101003', 'ACC002', 'ACC004',    500.50, 'SUCCESS', '红包',       'APP'),
('TXN20240102001', 'ACC005', 'ACC003',  80000.00, 'SUCCESS', '货款',       'API'),
('TXN20240102002', 'ACC004', 'ACC005',   2000.00, 'SUCCESS', '转账',       'WEB'),
('TXN20240103001', 'ACC001', 'ACC006',  15000.00, 'FAILED',  '账户已冻结', 'APP'),
('TXN20240103002', 'ACC007', 'ACC008',  30000.00, 'SUCCESS', '工程款',     'API'),
('TXN20240103003', 'ACC008', 'ACC009',   8800.00, 'SUCCESS', '服务费',     'WEB'),
('TXN20240104001', 'ACC010', 'ACC001', 200000.00, 'SUCCESS', '投资回款',   'API'),
('TXN20240104002', 'ACC003', 'ACC007',  12000.00, 'SUCCESS', '合作款',     'WEB'),
('TXN20240105001', 'ACC001', 'ACC003',   3500.00, 'SUCCESS', '购物',       'APP'),
('TXN20240105002', 'ACC005', 'ACC010',  60000.00, 'SUCCESS', '大额转账',   'API'),
('TXN20240106001', 'ACC002', 'ACC003',   1200.00, 'SUCCESS', '借款',       'APP'),
('TXN20240106002', 'ACC007', 'ACC009',   4500.00, 'SUCCESS', '生活费',     'WEB'),
('TXN20240107001', 'ACC004', 'ACC001',    800.00, 'SUCCESS', '还款',       'APP'),
('TXN20240107002', 'ACC008', 'ACC005', 100000.00, 'SUCCESS', '货款结算',   'API'),
('TXN20240108001', 'ACC009', 'ACC002',   2200.00, 'SUCCESS', '转账',       'WEB'),
('TXN20240108002', 'ACC006', 'ACC004',    300.00, 'FAILED',  '账户已冻结', 'APP'),
('TXN20240109001', 'ACC010', 'ACC007',  75000.00, 'SUCCESS', '项目款',     'API'),
('TXN20240109002', 'ACC001', 'ACC009',    950.00, 'SUCCESS', '小额转账',   'WEB');

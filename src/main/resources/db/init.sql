-- ============================================
-- RailRush 火车票预订系统 数据库表结构 + 初始数据
-- ============================================
DROP DATABASE IF EXISTS railrush;
CREATE DATABASE IF NOT EXISTS railrush DEFAULT CHARSET utf8mb4;
USE railrush;

-- ========== 建表 ==========

-- 1. 用户表
CREATE TABLE user (
                      id          BIGINT PRIMARY KEY AUTO_INCREMENT,
                      phone       VARCHAR(11)  NOT NULL UNIQUE COMMENT '手机号',
                      password    VARCHAR(128) NOT NULL COMMENT '密码',
                      nickname    VARCHAR(50)  DEFAULT '' COMMENT '用户名',
                      email       VARCHAR(100) DEFAULT '' COMMENT '邮箱',
                      role        VARCHAR(20)  DEFAULT '' COMMENT '用户角色',
                      created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
                      updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '用户表';

-- 2. 站点表（无code字段）
CREATE TABLE station (
                         id    INT PRIMARY KEY AUTO_INCREMENT,
                         name  VARCHAR(50) NOT NULL COMMENT '站点名称'
) COMMENT '站点表';

-- 3. 车次表
CREATE TABLE train (
                       id              BIGINT PRIMARY KEY AUTO_INCREMENT,
                       train_no        VARCHAR(20) NOT NULL COMMENT '车次号',
                       from_station_id INT NOT NULL COMMENT '出发站ID',
                       to_station_id   INT NOT NULL COMMENT '到达站ID',
                       start_time      TIME NOT NULL COMMENT '发车时间',
                       arrive_time     TIME NOT NULL COMMENT '到达时间',
                       duration        VARCHAR(20) NOT NULL COMMENT '历时',
                       distance        INT NOT NULL COMMENT '里程(公里)',
                       status          TINYINT DEFAULT 1 COMMENT '1运行 0停运',
                       created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
                       UNIQUE KEY uk_train_route (train_no, from_station_id, to_station_id)
) COMMENT '车次表';

-- 4. 车次每日库存表
CREATE TABLE train_stock (
                             id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                             train_id    BIGINT NOT NULL COMMENT '车次ID',
                             train_date  DATE NOT NULL COMMENT '运行日期',
                             seat_type   VARCHAR(20) NOT NULL COMMENT '座位类型:SEC二等座/FIR一等座/BUS商务座/SLE卧铺/HAR硬座/SOF软座/STA无座',
                             price       DECIMAL(10,2) NOT NULL COMMENT '票价',
                             total       INT NOT NULL DEFAULT 200 COMMENT '总票数',
                             sold        INT NOT NULL DEFAULT 0 COMMENT '已售数量',
                             stock       INT GENERATED ALWAYS AS (total - sold) STORED COMMENT '剩余库存',
                             created_at  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                             UNIQUE KEY uk_stock (train_id, train_date, seat_type)
) COMMENT '车次每日库存表';

-- 5. 常用乘车人表
CREATE TABLE passenger (
                           id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                           user_id     BIGINT NOT NULL COMMENT '用户ID',
                           name        VARCHAR(50) NOT NULL COMMENT '乘车人姓名',
                           id_card     VARCHAR(18) NOT NULL COMMENT '身份证号',
                           phone       VARCHAR(11) DEFAULT '' COMMENT '手机号',
                           created_at  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                           INDEX idx_user (user_id)
) COMMENT '常用乘车人表';

-- 6. 订单表
CREATE TABLE `order` (
                         id                BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                         order_no          VARCHAR(32) NOT NULL UNIQUE COMMENT '订单号',
                         user_id           BIGINT NOT NULL COMMENT '用户ID',
                         train_id          BIGINT NOT NULL COMMENT '车次ID',
                         train_no          VARCHAR(20) NOT NULL COMMENT '车次号',
                         from_station_id   INT NOT NULL COMMENT '出发站ID',
                         to_station_id     INT NOT NULL COMMENT '到达站ID',
                         from_station_name VARCHAR(50) NOT NULL COMMENT '出发站名称',
                         to_station_name   VARCHAR(50) NOT NULL COMMENT '到达站名称',
                         train_date        DATE NOT NULL COMMENT '乘车日期',
                         start_time        TIME NOT NULL COMMENT '发车时间',
                         arrive_time       TIME NOT NULL COMMENT '到达时间',
                         seat_type         VARCHAR(20) NOT NULL COMMENT '座位类型',
                         seat_count        INT NOT NULL DEFAULT 1 COMMENT '购票数量',
                         total_amount      DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '订单总金额',
                         status            TINYINT NOT NULL DEFAULT 0 COMMENT '订单状态:0排队 1成功 2失败 3已支付 4已退 5取消',
                         wait_count        INT DEFAULT 0 COMMENT '排队人数',
                         created_at        DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                         pay_time          DATETIME COMMENT '支付时间',
                         INDEX idx_user (user_id),
                         INDEX idx_status (status)
) COMMENT '订单表';

-- 7. 订单乘车人表
CREATE TABLE order_ticket (
                              id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                              order_no        VARCHAR(32) NOT NULL COMMENT '订单号',
                              passenger_id    BIGINT NOT NULL COMMENT '乘车人ID',
                              passenger_name  VARCHAR(50) NOT NULL COMMENT '乘车人姓名',
                              id_card         VARCHAR(18) NOT NULL COMMENT '身份证号',
                              seat_no         VARCHAR(10) DEFAULT '' COMMENT '座位号',
                              seat_type       VARCHAR(20) NOT NULL COMMENT '座位类型',
                              ticket_price    DECIMAL(10,2) NOT NULL COMMENT '票价',
                              created_at      DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                              INDEX idx_order (order_no)
) COMMENT '订单乘车人表';

-- 8. 支付记录表
CREATE TABLE payment (
                         id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                         order_id    BIGINT NOT NULL COMMENT '订单ID',
                         order_no    VARCHAR(32) NOT NULL COMMENT '订单号',
                         amount      DECIMAL(10,2) NOT NULL COMMENT '支付金额',
                         pay_type    TINYINT DEFAULT 1 COMMENT '支付方式:1支付宝 2微信 3银行卡',
                         status      TINYINT DEFAULT 0 COMMENT '支付状态:0待支付 1已支付 2已退款',
                         pay_time    DATETIME COMMENT '支付时间',
                         created_at  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                         INDEX idx_order (order_id)
) COMMENT '支付记录表';

-- 9. 退票记录表
CREATE TABLE refund (
                        id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                        order_id        BIGINT NOT NULL COMMENT '订单ID',
                        order_no        VARCHAR(32) NOT NULL COMMENT '订单号',
                        user_id         BIGINT NOT NULL COMMENT '用户ID',
                        total_amount    DECIMAL(10,2) NOT NULL COMMENT '订单总金额',
                        refund_fee      DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '退票手续费',
                        refund_amount   DECIMAL(10,2) NOT NULL COMMENT '实际退款金额',
                        reason          VARCHAR(100) DEFAULT '' COMMENT '退票原因',
                        remark          VARCHAR(500) DEFAULT '' COMMENT '备注',
                        status          TINYINT DEFAULT 0 COMMENT '退票状态:0处理中 1已退款 2失败',
                        created_at      DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        INDEX idx_order (order_id)
) COMMENT '退票记录表';

-- 10. 钱包表
CREATE TABLE wallet (
                        id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                        user_id     BIGINT NOT NULL UNIQUE COMMENT '用户ID（一人一钱包）',
                        balance     DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '余额',
                        created_at  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                        INDEX idx_user (user_id)
) COMMENT '钱包表';

-- 11. 钱包流水表
CREATE TABLE wallet_record (
                        id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                        wallet_id   BIGINT NOT NULL COMMENT '钱包ID',
                        user_id     BIGINT NOT NULL COMMENT '用户ID',
                        amount      DECIMAL(10,2) NOT NULL COMMENT '变动金额（正数充值/退款，负数消费）',
                        type        TINYINT NOT NULL COMMENT '类型:1充值 2消费 3退款',
                        order_id    BIGINT DEFAULT NULL COMMENT '关联订单ID（消费/退款时）',
                        remark      VARCHAR(200) DEFAULT '' COMMENT '备注',
                        created_at  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        INDEX idx_wallet (wallet_id),
                        INDEX idx_user (user_id)
) COMMENT '钱包流水表';


-- ============================================
-- 初始数据
-- ============================================

-- 测试用户
INSERT INTO user (phone, password, nickname,role) VALUES
    ('17706813489', '1234', 'Zac', 'admin');

-- ========== 站点（5个城市） ==========
-- 北京1  上海2  广州3  成都4  武汉5

INSERT INTO station (id, name) VALUES
                                   (1, '北京'),
                                   (2, '上海'),
                                   (3, '广州'),
                                   (4, '成都'),
                                   (5, '武汉');

-- ========== 车次 ==========
-- 每对城市双向各 2 趟：G1xxx 早班 + G2xxx 午班
-- 共 5×4×2 = 40 趟

-- ---- 第一班次 G1001-G1020（早班） ----

INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration, distance) VALUES
-- 北京(1)出发
('G1001', 1, 2, '07:00', '11:28', '4小时28分钟', 1318),   -- 北京→上海
('G1002', 1, 3, '07:30', '15:10', '7小时40分钟', 2298),   -- 北京→广州
('G1003', 1, 4, '08:00', '18:58', '10小时58分钟', 2088),  -- 北京→成都
('G1004', 1, 5, '08:05', '12:17', '4小时12分钟', 1229),   -- 北京→武汉
-- 上海(2)出发
('G1005', 2, 1, '07:00', '11:28', '4小时28分钟', 1318),   -- 上海→北京
('G1006', 2, 3, '07:30', '14:28', '6小时58分钟', 1790),   -- 上海→广州
('G1007', 2, 4, '08:00', '19:58', '11小时58分钟', 2158),  -- 上海→成都
('G1008', 2, 5, '07:25', '11:38', '4小时13分钟', 813),    -- 上海→武汉
-- 广州(3)出发
('G1009', 3, 1, '08:00', '16:00', '8小时0分钟', 2298),    -- 广州→北京
('G1010', 3, 2, '07:30', '14:28', '6小时58分钟', 1790),   -- 广州→上海
('G1011', 3, 4, '07:00', '15:58', '8小时58分钟', 1897),   -- 广州→成都
('G1012', 3, 5, '07:30', '11:28', '3小时58分钟', 1069),   -- 广州→武汉
-- 成都(4)出发
('G1013', 4, 1, '07:00', '17:58', '10小时58分钟', 2088),  -- 成都→北京
('G1014', 4, 2, '08:10', '20:08', '11小时58分钟', 2158),  -- 成都→上海
('G1015', 4, 3, '08:00', '16:58', '8小时58分钟', 1897),   -- 成都→广州
('G1016', 4, 5, '08:30', '17:48', '9小时18分钟', 1194),   -- 成都→武汉
-- 武汉(5)出发
('G1017', 5, 1, '08:00', '12:12', '4小时12分钟', 1229),   -- 武汉→北京
('G1018', 5, 2, '07:25', '11:38', '4小时13分钟', 813),    -- 武汉→上海
('G1019', 5, 3, '08:30', '12:28', '3小时58分钟', 1069),   -- 武汉→广州
('G1020', 5, 4, '07:45', '16:58', '9小时13分钟', 1194);   -- 武汉→成都

-- ---- 第二班次 G2001-G2020（午班） ----

INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration, distance) VALUES
-- 北京(1)出发
('G2001', 1, 2, '14:00', '18:28', '4小时28分钟', 1318),   -- 北京→上海
('G2002', 1, 3, '14:30', '22:10', '7小时40分钟', 2298),   -- 北京→广州
('G2003', 1, 4, '09:00', '19:58', '10小时58分钟', 2088),  -- 北京→成都
('G2004', 1, 5, '14:30', '18:42', '4小时12分钟', 1229),   -- 北京→武汉
-- 上海(2)出发
('G2005', 2, 1, '14:00', '18:28', '4小时28分钟', 1318),   -- 上海→北京
('G2006', 2, 3, '14:05', '21:03', '6小时58分钟', 1790),   -- 上海→广州
('G2007', 2, 4, '09:00', '20:58', '11小时58分钟', 2158),  -- 上海→成都
('G2008', 2, 5, '14:30', '18:43', '4小时13分钟', 813),    -- 上海→武汉
-- 广州(3)出发
('G2009', 3, 1, '13:20', '21:20', '8小时0分钟', 2298),    -- 广州→北京
('G2010', 3, 2, '14:05', '21:03', '6小时58分钟', 1790),   -- 广州→上海
('G2011', 3, 4, '13:00', '21:58', '8小时58分钟', 1897),   -- 广州→成都
('G2012', 3, 5, '13:20', '17:18', '3小时58分钟', 1069),   -- 广州→武汉
-- 成都(4)出发
('G2013', 4, 1, '09:00', '19:58', '10小时58分钟', 2088),  -- 成都→北京
('G2014', 4, 2, '09:30', '21:28', '11小时58分钟', 2158),  -- 成都→上海
('G2015', 4, 3, '14:00', '22:58', '8小时58分钟', 1897),   -- 成都→广州
('G2016', 4, 5, '14:30', '23:48', '9小时18分钟', 1194),   -- 成都→武汉
-- 武汉(5)出发
('G2017', 5, 1, '14:30', '18:42', '4小时12分钟', 1229),   -- 武汉→北京
('G2018', 5, 2, '14:05', '18:18', '4小时13分钟', 813),    -- 武汉→上海
('G2019', 5, 3, '14:00', '17:58', '3小时58分钟', 1069),   -- 武汉→广州
('G2020', 5, 4, '13:30', '22:43', '9小时13分钟', 1194);   -- 武汉→成都

-- ========== 库存（40车次 × 3天 × 5座位类型 = 600条） ==========

INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, s.seat_type,
       CASE s.seat_type
           WHEN 'SECOND_CLASS' THEN
               CASE
                   WHEN t.duration LIKE '0h%' THEN ROUND(50 + RAND() * 50, 2)
                   WHEN t.duration LIKE '3h%' THEN ROUND(200 + RAND() * 100, 2)
                   WHEN t.duration LIKE '4h%' THEN ROUND(350 + RAND() * 100, 2)
                   WHEN t.duration LIKE '7h%' THEN ROUND(500 + RAND() * 150, 2)
                   WHEN t.duration LIKE '8h%' THEN ROUND(550 + RAND() * 150, 2)
                   WHEN t.duration LIKE '9h%' THEN ROUND(600 + RAND() * 150, 2)
                   ELSE ROUND(700 + RAND() * 300, 2)
                   END
           WHEN 'FIRST_CLASS' THEN
               CASE
                   WHEN t.duration LIKE '0h%' THEN ROUND(80 + RAND() * 70, 2)
                   WHEN t.duration LIKE '3h%' THEN ROUND(350 + RAND() * 100, 2)
                   WHEN t.duration LIKE '4h%' THEN ROUND(550 + RAND() * 150, 2)
                   WHEN t.duration LIKE '7h%' THEN ROUND(800 + RAND() * 200, 2)
                   WHEN t.duration LIKE '8h%' THEN ROUND(850 + RAND() * 200, 2)
                   WHEN t.duration LIKE '9h%' THEN ROUND(950 + RAND() * 200, 2)
                   ELSE ROUND(1100 + RAND() * 400, 2)
                   END
           WHEN 'BUSINESS_CLASS' THEN
               CASE
                   WHEN t.duration LIKE '0h%' THEN ROUND(150 + RAND() * 100, 2)
                   WHEN t.duration LIKE '3h%' THEN ROUND(600 + RAND() * 200, 2)
                   WHEN t.duration LIKE '4h%' THEN ROUND(1000 + RAND() * 300, 2)
                   WHEN t.duration LIKE '7h%' THEN ROUND(1500 + RAND() * 300, 2)
                   WHEN t.duration LIKE '8h%' THEN ROUND(1600 + RAND() * 300, 2)
                   WHEN t.duration LIKE '9h%' THEN ROUND(1800 + RAND() * 300, 2)
                   ELSE ROUND(2000 + RAND() * 500, 2)
                   END
           WHEN 'SLEEPER_BERTH' THEN
               CASE
                   WHEN t.duration LIKE '3h%' THEN ROUND(250 + RAND() * 100, 2)
                   WHEN t.duration LIKE '4h%' THEN ROUND(350 + RAND() * 100, 2)
                   WHEN t.duration LIKE '7h%' THEN ROUND(450 + RAND() * 150, 2)
                   WHEN t.duration LIKE '8h%' THEN ROUND(500 + RAND() * 150, 2)
                   WHEN t.duration LIKE '9h%' THEN ROUND(550 + RAND() * 150, 2)
                   ELSE ROUND(600 + RAND() * 200, 2)
                   END
           ELSE -- STANDING
               CASE
                   WHEN t.duration LIKE '0h%' THEN ROUND(20 + RAND() * 20, 2)
                   WHEN t.duration LIKE '3h%' THEN ROUND(100 + RAND() * 50, 2)
                   WHEN t.duration LIKE '4h%' THEN ROUND(180 + RAND() * 50, 2)
                   WHEN t.duration LIKE '7h%' THEN ROUND(250 + RAND() * 80, 2)
                   WHEN t.duration LIKE '8h%' THEN ROUND(280 + RAND() * 80, 2)
                   WHEN t.duration LIKE '9h%' THEN ROUND(300 + RAND() * 80, 2)
                   ELSE ROUND(350 + RAND() * 150, 2)
                   END
           END,
       CASE s.seat_type
           WHEN 'SECOND_CLASS' THEN 200
           WHEN 'FIRST_CLASS' THEN 100
           WHEN 'BUSINESS_CLASS' THEN 50
           WHEN 'SLEEPER_BERTH' THEN 80
           ELSE 100
           END,
       FLOOR(RAND() * CASE s.seat_type
                          WHEN 'SECOND_CLASS' THEN 120
                          WHEN 'FIRST_CLASS' THEN 60
                          WHEN 'BUSINESS_CLASS' THEN 30
                          WHEN 'SLEEPER_BERTH' THEN 50
                          ELSE 70
           END)
FROM train t
         CROSS JOIN (
    SELECT 'SECOND_CLASS' AS seat_type UNION ALL
    SELECT 'FIRST_CLASS' UNION ALL
    SELECT 'BUSINESS_CLASS' UNION ALL
    SELECT 'SLEEPER_BERTH' UNION ALL
    SELECT 'STANDING'
) s
         CROSS JOIN (
    SELECT '2026-07-06' AS dt UNION ALL
    SELECT '2026-07-07' UNION ALL
    SELECT '2026-07-08'
) d;

-- 测试乘车人
INSERT INTO passenger (user_id, name, id_card, phone) VALUES
    (1, '张三', '110101199001011234', '13900139001'),
    (1, '李四', '310101198805052345', '13900139002'),
    (1, '王五', '440301199203033456', '13900139003');

-- ============================================
-- 订单相关测试数据
-- ============================================

-- 订单数据（包含不同状态）
INSERT INTO `order` (order_no, user_id, train_id, train_no, from_station_id, to_station_id, 
                     from_station_name, to_station_name, train_date, start_time, arrive_time, 
                     seat_type, seat_count, total_amount, status, pay_time) VALUES
-- 订单1: 已支付订单 - 北京→上海 G101 二等座 2人
('RR20260706000001', 1, 1, 'G101', 1, 2, '北京', '上海', '2026-07-06', '06:36', '11:58', 'SECOND_CLASS', 2, 880.00, 3, '2026-07-05 10:30:00'),
-- 订单2: 成功未支付 - 广州→深圳 G6201 一等座 1人
('RR20260706000002', 1, 37, 'G6201', 20, 32, '广州', '深圳', '2026-07-06', '06:30', '06:59', 'FIRST_CLASS', 1, 120.00, 1, NULL),
-- 订单3: 已退票订单 - 成都→重庆 G8501 商务座 1人
('RR20260706000003', 1, 43, 'G8501', 23, 4, '成都', '重庆', '2026-07-06', '07:00', '08:25', 'BUSINESS_CLASS', 1, 280.00, 4, '2026-07-05 14:20:00'),
-- 订单4: 排队中订单 - 武汉→长沙 G501 二等座 3人
('RR20260706000004', 1, 55, 'G501', 18, 19, '武汉', '长沙', '2026-07-06', '07:30', '08:58', 'SECOND_CLASS', 3, 450.00, 0, NULL),
-- 订单5: 已支付订单 - 上海→杭州 G7541 二等座 1人
('RR20260706000005', 1, 25, 'G7541', 2, 12, '上海', '杭州', '2026-07-06', '06:25', '07:11', 'SECOND_CLASS', 1, 75.00, 3, '2026-07-05 16:45:00');

-- 订单票数据
INSERT INTO order_ticket (order_no, passenger_id, passenger_name, id_card, seat_no, seat_type, ticket_price) VALUES
-- 订单1的2张票
('RR20260706000001', 1, '张三', '110101199001011234', '05A', 'SECOND_CLASS', 440.00),
('RR20260706000001', 2, '李四', '310101198805052345', '05B', 'SECOND_CLASS', 440.00),
-- 订单2的1张票
('RR20260706000002', 3, '王五', '440301199203033456', '02A', 'FIRST_CLASS', 120.00),
-- 订单3的1张票（已退）
('RR20260706000003', 1, '张三', '110101199001011234', '01F', 'BUSINESS_CLASS', 280.00),
-- 订单4的3张票（排队中）
('RR20260706000004', 1, '张三', '110101199001011234', '01A', 'SECOND_CLASS', 150.00),
('RR20260706000004', 2, '李四', '310101198805052345', '01B', 'SECOND_CLASS', 150.00),
('RR20260706000004', 3, '王五', '440301199203033456', '01C', 'SECOND_CLASS', 150.00),
-- 订单5的1张票
('RR20260706000005', 1, '张三', '110101199001011234', '08C', 'SECOND_CLASS', 75.00);

-- 支付记录数据
INSERT INTO payment (order_id, order_no, amount, pay_type, status, pay_time) VALUES
-- 订单1的支付记录（已支付）
(1, 'RR20260706000001', 880.00, 1, 1, '2026-07-05 10:30:00'),
-- 订单3的支付记录（已退款）
(3, 'RR20260706000003', 280.00, 2, 2, '2026-07-05 14:20:00'),
-- 订单5的支付记录（已支付）
(5, 'RR20260706000005', 75.00, 3, 1, '2026-07-05 16:45:00');

-- 退票记录数据
INSERT INTO refund (order_id, order_no, user_id, total_amount, refund_fee, refund_amount, reason, remark, status) VALUES
-- 订单3的退票记录
(3, 'RR20260706000003', 1, 280.00, 28.00, 252.00, '行程变更', '提前一天退票，收取10%手续费', 1);
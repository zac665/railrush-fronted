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
                              order_id        BIGINT NOT NULL COMMENT '订单ID',
                              passenger_id    BIGINT NOT NULL COMMENT '乘车人ID',
                              passenger_name  VARCHAR(50) NOT NULL COMMENT '乘车人姓名',
                              id_card         VARCHAR(18) NOT NULL COMMENT '身份证号',
                              seat_no         VARCHAR(10) DEFAULT '' COMMENT '座位号',
                              seat_type       VARCHAR(20) NOT NULL COMMENT '座位类型',
                              ticket_price    DECIMAL(10,2) NOT NULL COMMENT '票价',
                              created_at      DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                              INDEX idx_order (order_id)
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


-- ============================================
-- 初始数据
-- ============================================

-- 测试用户
INSERT INTO user (phone, password, nickname,role) VALUES
    ('17706813489', '1234', 'Zac', 'admin');

-- ========== 站点（覆盖全国31个省级行政区 + 重要枢纽城市） ==========
INSERT INTO station (name) VALUES
-- 四大直辖市
('北京'),           -- 1
('上海'),           -- 2
('天津'),           -- 3
('重庆'),           -- 4
-- 各省会/首府（按地理分区）
('石家庄'),         -- 5  河北
('太原'),           -- 6  山西
('呼和浩特'),       -- 7  内蒙古
('沈阳'),           -- 8  辽宁
('长春'),           -- 9  吉林
('哈尔滨'),         -- 10 黑龙江
('南京'),           -- 11 江苏
('杭州'),           -- 12 浙江
('合肥'),           -- 13 安徽
('福州'),           -- 14 福建
('南昌'),           -- 15 江西
('济南'),           -- 16 山东
('郑州'),           -- 17 河南
('武汉'),           -- 18 湖北
('长沙'),           -- 19 湖南
('广州'),           -- 20 广东
('南宁'),           -- 21 广西
('海口'),           -- 22 海南
('成都'),           -- 23 四川
('贵阳'),           -- 24 贵州
('昆明'),           -- 25 云南
('拉萨'),           -- 26 西藏
('西安'),           -- 27 陕西
('兰州'),           -- 28 甘肃
('西宁'),           -- 29 青海
('银川'),           -- 30 宁夏
('乌鲁木齐'),       -- 31 新疆
-- 重要枢纽/旅游城市
('深圳'),           -- 32
('青岛'),           -- 33
('厦门'),           -- 34
('大连'),           -- 35
('苏州'),           -- 36
('无锡'),           -- 37
('宁波'),           -- 38
('珠海'),           -- 39
('桂林'),           -- 40
('丽江'),           -- 41
('张家界'),         -- 42
('徐州'),           -- 43
('洛阳'),           -- 44
('襄阳'),           -- 45
('九江'),           -- 46
('烟台'),           -- 47
('温州'),           -- 48
('泉州'),           -- 49
('东莞'),           -- 50
('佛山');           -- 51

-- ========== 车次（真实运行时间） ==========
-- 京沪线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G101', 1, 2, '06:36', '11:58', '5h22m'),     -- 北京→上海
                                                                                                    ('G102', 2, 1, '07:00', '12:28', '5h28m'),     -- 上海→北京
                                                                                                    ('G103', 1, 2, '08:05', '13:28', '5h23m'),     -- 北京→上海
                                                                                                    ('G104', 2, 1, '14:00', '19:28', '5h28m'),     -- 上海→北京
                                                                                                    ('G105', 1, 2, '09:05', '14:17', '5h12m'),     -- 北京→上海(最快)
                                                                                                    ('G106', 2, 1, '15:00', '20:18', '5h18m');     -- 上海→北京

-- 京广线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G65',  1, 20, '09:05', '17:10', '8h05m'),    -- 北京→广州
                                                                                                    ('G66',  20, 1, '08:00', '16:00', '8h00m'),    -- 广州→北京
                                                                                                    ('G81',  1, 18, '08:05', '12:17', '4h12m'),    -- 北京→武汉
                                                                                                    ('G82',  18, 1, '14:30', '18:42', '4h12m'),    -- 武汉→北京
                                                                                                    ('G501', 1, 19, '08:35', '12:55', '4h20m'),    -- 北京→长沙
                                                                                                    ('G502', 19, 1, '13:20', '17:38', '4h18m');    -- 长沙→北京

-- 京哈线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G381', 1, 8,  '07:00', '11:28', '4h28m'),    -- 北京→沈阳
                                                                                                    ('G382', 8,  1, '14:00', '18:23', '4h23m'),    -- 沈阳→北京
                                                                                                    ('G393', 1, 10, '06:30', '12:45', '6h15m'),    -- 北京→哈尔滨
                                                                                                    ('G394', 10, 1, '08:15', '14:30', '6h15m');    -- 哈尔滨→北京

-- 沪昆线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G1301', 2, 25, '08:00', '18:56', '10h56m'),  -- 上海→昆明
                                                                                                    ('G1302', 25, 2, '07:30', '18:28', '10h58m'),  -- 昆明→上海
                                                                                                    ('G1371', 2, 19, '07:25', '11:38', '4h13m'),   -- 上海→长沙
                                                                                                    ('G1372', 19, 2, '14:05', '18:18', '4h13m'),   -- 长沙→上海
                                                                                                    ('G7541', 2, 12, '06:25', '07:11', '0h46m'),   -- 上海→杭州
                                                                                                    ('G7542', 12, 2, '20:00', '20:46', '0h46m'),   -- 杭州→上海
                                                                                                    ('G7501', 2, 36, '07:10', '07:38', '0h28m'),   -- 上海→苏州
                                                                                                    ('G7502', 36, 2, '18:30', '18:58', '0h28m');   -- 苏州→上海

-- 广深线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G6201', 20, 32, '06:30', '06:59', '0h29m'),  -- 广州→深圳
                                                                                                    ('G6202', 32, 20, '07:15', '07:44', '0h29m'),  -- 深圳→广州
                                                                                                    ('G6203', 20, 32, '08:00', '08:30', '0h30m'),  -- 广州→深圳
                                                                                                    ('G6204', 32, 20, '09:00', '09:29', '0h29m'),  -- 深圳→广州
                                                                                                    ('G6205', 20, 32, '10:15', '10:44', '0h29m'),  -- 广州→深圳
                                                                                                    ('G6206', 32, 20, '11:30', '11:59', '0h29m');  -- 深圳→广州

-- 成渝线
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G8501', 23, 4, '07:00', '08:25', '1h25m'),   -- 成都→重庆
                                                                                                    ('G8502', 4, 23, '09:00', '10:28', '1h28m'),   -- 重庆→成都
                                                                                                    ('G8503', 23, 4, '10:30', '11:52', '1h22m'),   -- 成都→重庆
                                                                                                    ('G8504', 4, 23, '14:00', '15:28', '1h28m'),   -- 重庆→成都
                                                                                                    ('G8505', 23, 4, '16:00', '17:18', '1h18m');   -- 成都→重庆(最快)

-- 东南沿海
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G1671', 2, 14, '07:10', '12:08', '4h58m'),   -- 上海→福州
                                                                                                    ('G1672', 14, 2, '13:30', '18:28', '4h58m'),   -- 福州→上海
                                                                                                    ('D3219', 14, 34, '08:00', '09:48', '1h48m'),  -- 福州→厦门
                                                                                                    ('D3220', 34, 14, '15:00', '16:52', '1h52m'),  -- 厦门→福州
                                                                                                    ('D2281', 34, 32, '09:30', '12:55', '3h25m'),  -- 厦门→深圳
                                                                                                    ('D2282', 32, 34, '14:10', '17:38', '3h28m');  -- 深圳→厦门

-- 华中地区
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G501', 18, 19, '07:30', '08:58', '1h28m'),   -- 武汉→长沙
                                                                                                    ('G502', 19, 18, '09:30', '10:55', '1h25m'),   -- 长沙→武汉
                                                                                                    ('G503', 18, 17, '08:00', '09:55', '1h55m'),   -- 武汉→郑州
                                                                                                    ('G504', 17, 18, '16:00', '18:02', '2h02m'),   -- 郑州→武汉
                                                                                                    ('G1720', 17, 2, '07:30', '12:18', '4h48m'),   -- 郑州→上海
                                                                                                    ('G1721', 2, 17, '14:00', '18:48', '4h48m');   -- 上海→郑州

-- 西南方向
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G1371', 20, 23, '07:00', '15:58', '8h58m'),  -- 广州→成都
                                                                                                    ('G1372', 23, 20, '08:10', '17:08', '8h58m'),  -- 成都→广州
                                                                                                    ('G2903', 20, 24, '08:00', '13:15', '5h15m'),  -- 广州→贵阳
                                                                                                    ('G2904', 24, 20, '14:30', '19:48', '5h18m'),  -- 贵阳→广州
                                                                                                    ('G1535', 23, 25, '09:00', '14:25', '5h25m'),  -- 成都→昆明
                                                                                                    ('G1536', 25, 23, '10:00', '15:28', '5h28m');  -- 昆明→成都

-- 西北方向
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G1970', 1, 27, '08:10', '13:48', '5h38m'),   -- 北京→西安
                                                                                                    ('G1971', 27, 1, '14:30', '20:08', '5h38m'),   -- 西安→北京
                                                                                                    ('G2021', 27, 28, '07:00', '10:12', '3h12m'),  -- 西安→兰州
                                                                                                    ('G2022', 28, 27, '14:00', '17:15', '3h15m'),  -- 兰州→西安
                                                                                                    ('G1875', 1, 28, '07:25', '16:45', '9h20m'),   -- 北京→兰州
                                                                                                    ('G1876', 28, 1, '08:00', '17:25', '9h25m');   -- 兰州→北京

-- 山东方向
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G175', 1, 16, '07:20', '09:38', '2h18m'),    -- 北京→济南
                                                                                                    ('G176', 16, 1, '18:00', '20:18', '2h18m'),    -- 济南→北京
                                                                                                    ('G281', 1, 33, '07:15', '10:55', '3h40m'),    -- 北京→青岛
                                                                                                    ('G282', 33, 1, '14:30', '18:08', '3h38m'),    -- 青岛→北京
                                                                                                    ('G283', 16, 33, '08:30', '10:48', '2h18m');   -- 济南→青岛

-- 东北方向
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G701', 8,  9,  '06:50', '08:02', '1h12m'),   -- 沈阳→长春
                                                                                                    ('G702', 9,  8,  '09:00', '10:12', '1h12m'),   -- 长春→沈阳
                                                                                                    ('G703', 9,  10, '07:30', '08:42', '1h12m'),   -- 长春→哈尔滨
                                                                                                    ('G704', 10, 9,  '14:00', '15:15', '1h15m'),   -- 哈尔滨→长春
                                                                                                    ('G755', 8,  35, '08:00', '09:48', '1h48m');   -- 沈阳→大连

-- 天津/河北
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('C2001', 1, 3, '06:00', '06:32', '0h32m'),   -- 北京→天津(城际)
                                                                                                    ('C2002', 3, 1, '07:00', '07:33', '0h33m'),   -- 天津→北京
                                                                                                    ('C2003', 1, 3, '08:15', '08:47', '0h32m'),   -- 北京→天津
                                                                                                    ('C2004', 3, 1, '09:30', '10:03', '0h33m'),   -- 天津→北京
                                                                                                    ('G527',  1, 5, '07:40', '09:08', '1h28m'),   -- 北京→石家庄
                                                                                                    ('G528',  5, 1, '17:00', '18:25', '1h25m');   -- 石家庄→北京

-- 山西/内蒙古
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G601', 1, 6,  '07:15', '10:02', '2h47m'),   -- 北京→太原
                                                                                                    ('G602', 6,  1, '14:30', '17:15', '2h45m'),   -- 太原→北京
                                                                                                    ('G2481', 1, 7, '08:20', '13:10', '4h50m'),   -- 北京→呼和浩特
                                                                                                    ('G2482', 7,  1, '14:00', '18:55', '4h55m');  -- 呼和浩特→北京

-- 广西/海南
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G2911', 20, 21, '07:30', '11:15', '3h45m'),  -- 广州→南宁
                                                                                                    ('G2912', 21, 20, '13:00', '16:48', '3h48m'),  -- 南宁→广州
                                                                                                    ('G2913', 20, 40, '09:00', '11:45', '2h45m'),  -- 广州→桂林
                                                                                                    ('G2914', 40, 20, '15:00', '17:48', '2h48m'),  -- 桂林→广州
                                                                                                    ('C7351', 20, 22, '08:00', '11:35', '3h35m');  -- 广州→海口(轮渡)

-- 江浙沪短途
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G7505', 2,  37, '07:20', '07:50', '0h30m'),  -- 上海→无锡
                                                                                                    ('G7506', 37, 2,  '19:00', '19:30', '0h30m'),  -- 无锡→上海
                                                                                                    ('G7581', 2,  38, '06:45', '08:22', '1h37m'),  -- 上海→宁波
                                                                                                    ('G7582', 38, 2,  '16:00', '17:35', '1h35m'),  -- 宁波→上海
                                                                                                    ('G7641', 12, 38, '08:00', '09:28', '1h28m'),  -- 杭州→宁波
                                                                                                    ('G7642', 38, 12, '18:00', '19:25', '1h25m');  -- 宁波→杭州

-- 安徽/江西
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G7375', 2,  13, '07:00', '09:52', '2h52m'),  -- 上海→合肥
                                                                                                    ('G7376', 13, 2,  '14:30', '17:18', '2h48m'),  -- 合肥→上海
                                                                                                    ('G1391', 2,  15, '07:30', '11:08', '3h38m'),  -- 上海→南昌
                                                                                                    ('G1392', 15, 2,  '13:00', '16:42', '3h42m'),  -- 南昌→上海
                                                                                                    ('G1619', 15, 46, '08:00', '09:08', '1h08m');  -- 南昌→九江

-- 其他跨省线路
INSERT INTO train (train_no, from_station_id, to_station_id, start_time, arrive_time, duration) VALUES
                                                                                                    ('G2865', 1, 23, '08:00', '18:58', '10h58m'),  -- 北京→成都
                                                                                                    ('G2866', 23, 1, '07:00', '17:58', '10h58m'),  -- 成都→北京
                                                                                                    ('G1305', 1, 12, '07:45', '13:18', '5h33m'),   -- 北京→杭州
                                                                                                    ('G1306', 12, 1, '14:33', '20:05', '5h32m'),   -- 杭州→北京
                                                                                                    ('G85',   1, 24, '09:00', '17:28', '8h28m'),    -- 北京→贵阳
                                                                                                    ('G86',   24, 1, '08:30', '16:55', '8h25m');   -- 贵阳→北京


-- ========== 库存（为所有车次生成 2026-07-06 一天的初始库存） ==========
-- 使用 INSERT ... SELECT 批量生成，每种座位类型都插入
-- 注意：仅初始化1天数据，其他日期可通过应用层动态生成或定时任务补充

-- 二等座
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'SECOND_CLASS',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(50 + RAND() * 100, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(80 + RAND() * 120, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(150 + RAND() * 100, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(200 + RAND() * 150, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(300 + RAND() * 200, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(400 + RAND() * 200, 1)
           ELSE ROUND(500 + RAND() * 400, 1)
           END,
       200,
       ROUND(RAND() * 120)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
) d;

-- 一等座
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'FIRST_CLASS',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(80 + RAND() * 150, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(130 + RAND() * 180, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(250 + RAND() * 150, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(350 + RAND() * 200, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(500 + RAND() * 300, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(650 + RAND() * 300, 1)
           ELSE ROUND(800 + RAND() * 600, 1)
           END,
       100,
       ROUND(RAND() * 60)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
) d;

-- 商务座
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'BUSINESS_CLASS',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(150 + RAND() * 200, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(250 + RAND() * 300, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(450 + RAND() * 250, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(650 + RAND() * 350, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(900 + RAND() * 500, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(1200 + RAND() * 500, 1)
           ELSE ROUND(1500 + RAND() * 1000, 1)
           END,
       50,
       ROUND(RAND() * 30)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
) d;

-- 卧铺（仅长途车次）
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'SLEEPER_BERTH',
       CASE
           WHEN t.duration LIKE '6h%' THEN ROUND(300 + RAND() * 200, 1)
           WHEN t.duration LIKE '7h%' THEN ROUND(350 + RAND() * 200, 1)
           WHEN t.duration LIKE '8h%' THEN ROUND(400 + RAND() * 250, 1)
           WHEN t.duration LIKE '9h%' THEN ROUND(450 + RAND() * 250, 1)
           WHEN t.duration LIKE '10h%' THEN ROUND(500 + RAND() * 300, 1)
           ELSE ROUND(600 + RAND() * 400, 1)
           END,
       80,
       ROUND(RAND() * 50)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt UNION ALL
    SELECT '2026-05-07' UNION ALL
    SELECT '2026-05-08'
) d
WHERE CAST(SUBSTRING_INDEX(t.duration, 'h', 1) AS UNSIGNED) >= 6;

-- 硬座（普速列车）
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'HARD_SEAT',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(20 + RAND() * 30, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(30 + RAND() * 40, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(50 + RAND() * 50, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(80 + RAND() * 60, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(120 + RAND() * 80, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(160 + RAND() * 100, 1)
           ELSE ROUND(200 + RAND() * 150, 1)
           END,
       150,
       ROUND(RAND() * 100)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
) d;

-- 软座
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'SOFT_SEAT',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(40 + RAND() * 50, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(60 + RAND() * 70, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(100 + RAND() * 80, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(150 + RAND() * 100, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(220 + RAND() * 130, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(300 + RAND() * 150, 1)
           ELSE ROUND(380 + RAND() * 200, 1)
           END,
       100,
       ROUND(RAND() * 70)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
) d;

-- 无座
INSERT INTO train_stock (train_id, train_date, seat_type, price, total, sold)
SELECT t.id, d.dt, 'STANDING',
       CASE
           WHEN t.duration LIKE '0h%' THEN ROUND(20 + RAND() * 30, 1)
           WHEN t.duration LIKE '1h%' THEN ROUND(30 + RAND() * 40, 1)
           WHEN t.duration LIKE '2h%' THEN ROUND(50 + RAND() * 50, 1)
           WHEN t.duration LIKE '3h%' THEN ROUND(80 + RAND() * 60, 1)
           WHEN t.duration LIKE '4h%' THEN ROUND(120 + RAND() * 80, 1)
           WHEN t.duration LIKE '5h%' THEN ROUND(160 + RAND() * 100, 1)
           ELSE ROUND(200 + RAND() * 150, 1)
           END,
       100,
       ROUND(RAND() * 80)
FROM train t
         CROSS JOIN (
    SELECT '2026-05-06' AS dt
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
INSERT INTO order_ticket (order_id, passenger_id, passenger_name, id_card, seat_no, seat_type, ticket_price) VALUES
-- 订单1的2张票
(1, 1, '张三', '110101199001011234', '05A', 'SECOND_CLASS', 440.00),
(1, 2, '李四', '310101198805052345', '05B', 'SECOND_CLASS', 440.00),
-- 订单2的1张票
(2, 3, '王五', '440301199203033456', '02A', 'FIRST_CLASS', 120.00),
-- 订单3的1张票（已退）
(3, 1, '张三', '110101199001011234', '01F', 'BUSINESS_CLASS', 280.00),
-- 订单4的3张票（排队中）
(4, 1, '张三', '110101199001011234', '01A', 'SECOND_CLASS', 150.00),
(4, 2, '李四', '310101198805052345', '01B', 'SECOND_CLASS', 150.00),
(4, 3, '王五', '440301199203033456', '01C', 'SECOND_CLASS', 150.00),
-- 订单5的1张票
(5, 1, '张三', '110101199001011234', '08C', 'SECOND_CLASS', 75.00);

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
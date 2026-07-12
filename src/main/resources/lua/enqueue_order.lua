-- ============================================
-- Lua 脚本：订单入队并返回排队位置
-- ============================================
-- 作用：将订单加入车次的排队队列（Redis ZSET 有序集合），并返回当前排队位置
-- 原理：
--   ZADD：将订单号作为 member、时间戳作为 score 加入 ZSET，按提交时间升序排列
--   ZRANK：查询该订单在 ZSET 中的排名（从 0 开始），即前方还有几个订单排队
--   整个脚本原子执行，保证入队和查询位置的一致性
--
-- 输入参数：
--   KEYS[1] = 排队队列 key，格式: railrush:queue:{trainNo}:{date}:{seatType}
--             例如: railrush:queue:G1101:2025-10-01:1
--   ARGV[1] = 订单号（唯一标识，作为 ZSET 的 member）
--   ARGV[2] = 当前时间戳（毫秒），作为 ZSET 的 score，越小越靠前
--
-- 返回值：
--   >=0 = 当前排队位置（0 表示排在最前面，没有人在前方等待）

-- 提取订单号和时间戳 score
local orderId = ARGV[1]
local score = tonumber(ARGV[2])
-- ZADD：将订单加入有序集合，score 为提交时间戳，越小越靠前
redis.call('ZADD', KEYS[1], score, orderId)
-- ZRANK：查询该订单的排名（从 0 开始），0 表示第一个
local rank = redis.call('ZRANK', KEYS[1], orderId)
-- 返回排队位置，前端可理解为"前方还有 rank 订单排队"
return rank
-- ============================================
-- Lua 脚本：原子扣减库存（防止超卖）
-- ============================================
-- 作用：在高并发场景下原子扣减 Redis 中的车次库存，防止超卖
-- 原理：Lua 脚本在 Redis 中单线程原子执行，不会被其他命令打断
--
-- 输入参数：
--   KEYS[1] = 库存 key，格式: railrush:stock:{trainNo}:{date}:{seatType}
--             例如: railrush:stock:G1101:2024-10-01:1
--   ARGV[1] = 需要扣减的数量（如购买 3 张票则传 3）
--
-- 返回值：
--   1  = 扣减成功
--   0  = 库存不足，扣减失败
--  -1  = 库存 key 不存在（车次库存未初始化到 Redis）

-- 从 Redis 中 GET 当前库存值，返回字符串，用 tonumber 转为数字
local stock = tonumber(redis.call('GET', KEYS[1]))
-- 如果库存 key 不存在（返回 nil），说明车次库存未初始化，返回 -1
if stock == nil then
    return -1
end
-- 将传入的扣减数量 ARGV[1] 转为数字
local count = tonumber(ARGV[1])
-- 判断剩余库存是否 >= 需要扣减的数量
if stock >= count then
    -- 库存充足，使用 DECRBY 原子扣减指定数量
    redis.call('DECRBY', KEYS[1], count)
    return 1
else
    -- 库存不足，不执行扣减，返回 0 表示失败
    return 0
end

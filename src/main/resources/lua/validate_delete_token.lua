-- ============================================
-- Lua 脚本：原子校验并删除提交令牌
-- ============================================
-- 作用：校验令牌是否属于当前用户，校验通过后立即删除，保证令牌一次性使用
-- 原理：
--   GET：获取令牌对应的 userId
--   比较：校验是否与当前用户一致
--   DEL：校验通过后原子删除，防止并发重复提交
--
-- 输入参数：
--   KEYS[1] = 令牌 key，格式: railrush:submit:token:{uuid}
--   ARGV[1] = 当前用户ID（字符串）
--
-- 返回值：
--   1  = 校验通过并已删除
--   0  = 令牌不存在或已过期
--  -1  = 令牌与当前用户不匹配

local key = KEYS[1]
local expectedUserId = ARGV[1]

local value = redis.call('GET', key)
if value == false then
    return 0
end
if tostring(value) ~= tostring(expectedUserId) then
    return -1
end
redis.call('DEL', key)
return 1

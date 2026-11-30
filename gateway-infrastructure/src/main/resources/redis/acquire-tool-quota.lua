-- 计数以 Redis 时间为准，各网关实例在同一 UTC 整点切换窗口。
local keyCount = tonumber(redis.call('GET', KEYS[1]) or '0')
local now = tonumber(redis.call('TIME')[1])
local nextHour = now - now % 3600 + 3600

if keyCount >= tonumber(ARGV[1]) then
    return nextHour - now
end

if redis.call('INCR', KEYS[1]) == 1 then
    redis.call('EXPIREAT', KEYS[1], nextHour)
end
return 0

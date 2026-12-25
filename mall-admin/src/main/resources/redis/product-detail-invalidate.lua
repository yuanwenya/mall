-- KEYS: 详情、栅栏。ARGV[1]: 失效事件中的19位商品版本。
local version = ARGV[1]
local function validVersion(v)
    return #v == 19 and string.match(v, '^%d+$') ~= nil
        and v <= '9223372036854775807'
end
assert(validVersion(version), 'invalid version')
local fence = redis.call('GET', KEYS[2]) or ''
assert(fence == '' or validVersion(fence), 'invalid stored fence')
if fence == '' or version > fence then
    -- 不设置TTL，防止慢请求在栅栏过期后复活旧值。
    redis.call('SET', KEYS[2], version)
end
-- 重复/乱序事件可导致额外回源，但不会让版本倒退。
redis.call('DEL', KEYS[1])
return 1

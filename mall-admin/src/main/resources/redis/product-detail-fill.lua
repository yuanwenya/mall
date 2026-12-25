-- KEYS: 详情、栅栏。ARGV: 模式、内容、版本或查询前栅栏、TTL秒数。
local mode, value, version = ARGV[1], ARGV[2], ARGV[3]
local ttl = tonumber(ARGV[4])
local function validVersion(v)
    return #v == 19 and string.match(v, '^%d+$') ~= nil
        and v <= '9223372036854775807'
end
assert(mode == 'DETAIL' or mode == 'NOT_FOUND', 'invalid mode')
assert(ttl and ttl >= 1 and ttl <= 150 and ttl == math.floor(ttl), 'invalid TTL')
assert(value and #value > 0, 'empty value')
assert((mode == 'NOT_FOUND' and version == '') or validVersion(version), 'invalid version')
local fence = redis.call('GET', KEYS[2]) or ''
assert(fence == '' or validVersion(fence), 'invalid stored fence')

if mode == 'NOT_FOUND' then
    -- 只在回源期间版本未变化时写入不存在标记；不删除/降低已有栅栏。
    if fence ~= version then return 0 end
else
    -- 19位补零字符串按字典序比较，避免Lua浮点数损失BIGINT精度。
    if fence ~= '' and version < fence then return 0 end
    redis.call('SET', KEYS[2], version)
end
redis.call('SET', KEYS[1], value, 'EX', ARGV[4])
return 1

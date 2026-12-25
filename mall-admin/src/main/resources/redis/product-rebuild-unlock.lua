-- KEYS[1]=重建锁键；ARGV[1]=调用者本次领取的随机令牌。
local expected = ARGV[1]
assert(expected and #expected == 32 and string.match(expected, '^[0-9a-f]+$'), 'invalid token')
if redis.call('GET', KEYS[1]) == expected then
    return redis.call('DEL', KEYS[1])
end
return 0

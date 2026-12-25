-- One hash key per route + verified actor. Redis TIME avoids gateway clock skew.
local rate = tonumber(ARGV[1])
local capacity = tonumber(ARGV[2])
local clock = redis.call('TIME')
local now = tonumber(clock[1]) + tonumber(clock[2]) / 1000000
local old = redis.call('HMGET', KEYS[1], 'tokens', 'time')
local tokens = tonumber(old[1]) or capacity
local last = tonumber(old[2]) or now
tokens = math.min(capacity, tokens + math.max(0, now - last) * rate)
local allowed = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
end
redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'time', tostring(now))
redis.call('EXPIRE', KEYS[1], math.max(1, math.ceil(capacity / rate) * 2))
return allowed

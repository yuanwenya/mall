-- KEYS[1]=详情，KEYS[2]=版本栅栏；空字符串表示key不存在。
return {redis.call('GET', KEYS[1]) or '', redis.call('GET', KEYS[2]) or ''}

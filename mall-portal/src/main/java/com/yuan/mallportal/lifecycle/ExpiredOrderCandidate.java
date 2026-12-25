package com.yuan.mallportal.lifecycle;
import java.time.LocalDateTime;
/** Cursor order matches the existing (status, expire_at, id) index. */
public record ExpiredOrderCandidate(long id, LocalDateTime expireAt) {}


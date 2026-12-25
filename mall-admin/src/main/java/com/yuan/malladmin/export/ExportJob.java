package com.yuan.malladmin.export;

import java.time.LocalDateTime;

/** Persistence snapshot. token/fileName are never returned directly by the status API. */
public record ExportJob(String id, long ownerId, String filterJson, String traceId,
        String state, int attempts, String token, long upperId, long lastId,
        long rowsWritten, boolean cancelRequested, LocalDateTime deadlineAt,
        LocalDateTime leaseUntil, LocalDateTime expiresAt, String fileName,
        Long fileSize, String sha256, String errorCode, boolean expired) {
}

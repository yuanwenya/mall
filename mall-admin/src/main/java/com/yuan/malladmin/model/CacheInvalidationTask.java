package com.yuan.malladmin.model;

public record CacheInvalidationTask(Long id, String eventId, Long aggregateId,
        long aggregateVersion, int attempts, String leaseOwner) {
}

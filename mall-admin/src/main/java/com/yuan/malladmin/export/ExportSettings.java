package com.yuan.malladmin.export;

import java.nio.file.Path;

public record ExportSettings(int core, int max, int queue, int batch, long maxRows,
        long maxBytes, int leaseSeconds, int timeoutSeconds, int retentionSeconds,
        int ownerLimit, int globalLimit, int maxAttempts, Path directory) {
    public ExportSettings {
        if (core < 1 || max < core || max > 8 || queue < 1 || queue > 64
                || batch < 1 || batch > 500 || maxRows < 1 || maxRows > 1_000_000
                || maxBytes < 1024 || maxBytes > 100L * 1024 * 1024
                || leaseSeconds < 15 || leaseSeconds > 120
                || timeoutSeconds < 10 || timeoutSeconds > 600
                || retentionSeconds < timeoutSeconds + leaseSeconds + 30
                || retentionSeconds > 86400 || ownerLimit < 1 || ownerLimit > 10
                || globalLimit < ownerLimit || globalLimit > 500
                || maxAttempts < 1 || maxAttempts > 5 || directory == null) {
            throw new IllegalArgumentException("Invalid bounded export settings");
        }
    }
}

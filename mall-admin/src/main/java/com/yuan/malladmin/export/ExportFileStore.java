package com.yuan.malladmin.export;

import java.io.*;
import java.nio.channels.Channels;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.function.Predicate;

/** Dedicated shared directory. Only UUID job/attempt filenames are ever accepted. */
public class ExportFileStore {
    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private final Path root;
    private final long maxBytes;
    public record Artifact(String name, long size, String sha256) {}
    public record Candidate(String jobId, String token, String name) {}
    public ExportFileStore(Path directory, long maxBytes) throws IOException {
        Path normalized = directory.toAbsolutePath().normalize();
        Files.createDirectories(normalized);
        if (Files.isSymbolicLink(normalized) || !normalized.equals(normalized.toRealPath())) {
            throw new IOException("Export directory must be a real dedicated path");
        }
        this.root = normalized; this.maxBytes = maxBytes;
    }
    public Path path(String name) {
        if (name == null || !name.matches(UUID_PATTERN + "\\." + UUID_PATTERN + "\\.(part|csv)")) {
            throw new IllegalArgumentException("Invalid export artifact name");
        }
        Path result = root.resolve(name).normalize();
        if (!root.equals(result.getParent())) throw new IllegalArgumentException("Artifact escaped export directory");
        return result;
    }
    public String base(ExportJob job) { return job.id() + "." + job.token(); }
    public OutputStream temporary(ExportJob job) throws IOException {
        if (Files.getFileStore(root).getUsableSpace() < maxBytes) throw new IOException("Insufficient export disk budget");
        return Files.newOutputStream(path(base(job) + ".part"), StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
    }
    protected void atomicMove(Path source, Path target) throws IOException {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) throw new FileAlreadyExistsException(target.toString());
        Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
    }
    public Artifact publish(ExportJob job, long size, String hash) throws IOException {
        if (size > maxBytes) throw new IOException("Export byte limit");
        String name = base(job) + ".csv";
        atomicMove(path(base(job) + ".part"), path(name));
        return new Artifact(name, size, hash);
    }
    public void remove(String name) throws IOException { Files.deleteIfExists(path(name)); }
    public InputStream openVerified(ExportJob job) throws IOException {
        if (job.fileName() == null || !job.fileName().equals(base(job) + ".csv")) {
            throw new IOException("Invalid persisted artifact");
        }
        var channel = Files.newByteChannel(path(job.fileName()), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
        try {
            if (job.fileSize() == null || channel.size() != job.fileSize()) throw new IOException("Artifact size mismatch");
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            var input = Channels.newInputStream(channel);
            for (int count; (count = input.read(buffer)) != -1;) hash.update(buffer, 0, count);
            if (!HexFormat.of().formatHex(hash.digest()).equals(job.sha256())) throw new IOException("Artifact digest mismatch");
            channel.position(0);
            return input;
        } catch (Exception failure) {
            channel.close();
            if (failure instanceof IOException io) throw io;
            throw new IOException("Artifact verification failed", failure);
        }
    }
    public void sweepJob(String jobId, Predicate<Candidate> keep) throws IOException {
        if (!jobId.matches(UUID_PATTERN)) throw new IllegalArgumentException("Invalid job ID");
        try (var entries = Files.newDirectoryStream(root, jobId + ".*")) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (!name.matches(UUID_PATTERN + "\\." + UUID_PATTERN + "\\.(part|csv)")) continue;
                String token = name.substring(37, 73);
                // Consult fresh DB state after discovering this file, not a stale job snapshot.
                if (!keep.test(new Candidate(jobId, token, name))) remove(name);
            }
        }
    }
    public static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        String leading = text.stripLeading();
        boolean formula = !leading.isEmpty() && "=+-@".indexOf(leading.charAt(0)) >= 0;
        if (formula || (!text.isEmpty() && "\t\r\n".indexOf(text.charAt(0)) >= 0)) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
    public static String csv(ExportRow row) {
        return String.join(",", cell(row.id()), cell(row.name()), cell(row.categoryId()),
                cell(row.brandId()), cell(row.minPrice()), cell(row.publishStatus()), cell(row.version())) + "\r\n";
    }
}

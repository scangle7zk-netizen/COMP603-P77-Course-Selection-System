package org.example.coursemanagement;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Append-only UTF-8 JSON Lines audit log, separate from the business snapshot. */
public final class FileAuditLog implements AuditSink {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final Set<String> FIELDS = Set.of(
            "version", "occurredAt", "operation", "actorRole", "actorId", "targetId", "result");
    private final Path file;

    public FileAuditLog(Path file) throws IOException {
        this.file = file.toAbsolutePath();
        if (!Files.isRegularFile(this.file)) throw new IOException("审计文件缺失或不是普通文件：" + this.file);
        validate();
    }

    static FileAuditLog initialize(Path file) throws IOException {
        var absolute = file.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Files.createFile(absolute); // CREATE_NEW semantics: never replace an existing log.
        return new FileAuditLog(absolute);
    }

    public List<Entry> entries() throws IOException {
        return validate();
    }

    @Override
    public void append(String operation, String role, String actor, String target, String result) throws IOException {
        validate();
        var entry = new Entry(1, Instant.now().toString(), operation, role, actor, target, result);
        validate(entry);
        var bytes = (JSON.toJson(entry) + "\n").getBytes(StandardCharsets.UTF_8);
        long originalSize = Files.size(file);
        try (var channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.position(originalSize);
            var buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        } catch (IOException exception) {
            try (var channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
                channel.truncate(originalSize);
                channel.force(true);
            } catch (IOException rollbackFailure) { exception.addSuppressed(rollbackFailure); }
            throw new IOException("审计记录追加失败：" + exception.getMessage(), exception);
        }
    }

    private List<Entry> validate() throws IOException {
        try {
            var text = Files.readString(file, StandardCharsets.UTF_8);
            var entries = new ArrayList<Entry>();
            if (text.isEmpty()) return List.of();
            if (!text.endsWith("\n")) throw new IllegalArgumentException("审计末行不完整，缺少换行");
            var lines = text.split("\n", -1);
            for (int index = 0; index < lines.length - 1; index++) {
                var line = lines[index];
                if (line.isBlank()) throw new IllegalArgumentException("审计文件包含空记录");
                var root = JSON.fromJson(line, JsonObject.class);
                if (root == null || !root.keySet().equals(FIELDS)) throw new IllegalArgumentException("审计字段缺失或未知");
                if (!root.get("version").toString().equals("1")) throw new IllegalArgumentException("审计格式版本不支持");
                for (var value : root.entrySet()) {
                    if (value.getKey().equals("version")) continue;
                    if (!value.getValue().isJsonPrimitive() || !value.getValue().getAsJsonPrimitive().isString()) {
                        throw new IllegalArgumentException("审计字段必须是文本");
                    }
                }
                var entry = JSON.fromJson(root, Entry.class);
                validate(entry);
                entries.add(entry);
            }
            return List.copyOf(entries);
        } catch (RuntimeException exception) {
            var reason = exception instanceof com.google.gson.JsonParseException ? "JSON语法或结构无效"
                    : exception instanceof IllegalArgumentException ? exception.getMessage() : "字段类型或结构无效";
            throw new IOException("审计文件格式损坏，未覆盖：" + file + "；" + reason, exception);
        }
    }

    private static void validate(Entry entry) {
        if (entry == null || entry.version() != 1 || blank(entry.occurredAt()) || blank(entry.operation()) || blank(entry.actorRole())
                || blank(entry.actorId()) || blank(entry.targetId()) || blank(entry.result())) {
            throw new IllegalArgumentException("审计六字段均不能为空");
        }
        if (!entry.occurredAt().endsWith("Z")) throw new IllegalArgumentException("审计时间必须使用 UTC Z 时区");
        Instant.parse(entry.occurredAt());
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }

    public record Entry(int version, String occurredAt, String operation, String actorRole, String actorId, String targetId,
                        String result) { }
}

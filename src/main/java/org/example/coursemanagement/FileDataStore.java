package org.example.coursemanagement;

import com.google.gson.JsonObject;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Coordinates safe first-run initialization and validation of both persistent files. */
public record FileDataStore(FileCourseSelectionRepository business, FileAuditLog audit) {
    public static FileDataStore openDefault() throws IOException {
        return open(Path.of("data", "state.json"), Path.of("data", "audit.jsonl"));
    }

    public static FileDataStore open(Path stateFile, Path auditFile) throws IOException {
        var state = stateFile.toAbsolutePath();
        var audit = auditFile.toAbsolutePath();
        if (!state.getParent().equals(audit.getParent())) {
            throw new IOException("业务文件和审计文件必须位于同一数据目录");
        }
        boolean stateExists = Files.exists(state);
        boolean auditExists = Files.exists(audit);
        if (!stateExists && auditExists) {
            throw new IOException("审计文件已存在但业务快照缺失，拒绝重建：" + state);
        }
        if (stateExists && !auditExists && !isVersionOne(state)) {
            throw new IOException("业务快照已存在但审计文件缺失，拒绝当作新数据集：" + audit);
        }
        if (!stateExists && !auditExists) {
            ensureEmptyDirectory(state.getParent());
            var repository = new FileCourseSelectionRepository(state);
            try {
                return new FileDataStore(repository, FileAuditLog.initialize(audit));
            } catch (IOException exception) {
                throw new IOException("业务快照已初始化，但审计文件初始化失败；请检查数据目录："
                        + exception.getMessage(), exception);
            }
        }
        // Validate audit before any version migration can modify the business file.
        var log = auditExists ? new FileAuditLog(audit) : null;
        var repository = new FileCourseSelectionRepository(state);
        // Version 1 predates persistent audit; its validated snapshot is backed up during migration.
        if (log == null) log = FileAuditLog.initialize(audit);
        return new FileDataStore(repository, log);
    }

    private static void ensureEmptyDirectory(Path directory) throws IOException {
        if (Files.exists(directory)) {
            try (var files = Files.list(directory)) {
                if (files.findAny().isPresent()) {
                    throw new IOException("数据目录非空但业务与审计文件均缺失，拒绝初始化：" + directory);
                }
            }
        }
    }

    private static boolean isVersionOne(Path state) throws IOException {
        try {
            var json = new GsonBuilder().setStrictness(Strictness.STRICT).create();
            var root = json.fromJson(Files.readString(state, StandardCharsets.UTF_8), JsonObject.class);
            return root != null && root.has("version") && root.get("version").toString().equals("1");
        } catch (RuntimeException exception) {
            return false;
        }
    }
}

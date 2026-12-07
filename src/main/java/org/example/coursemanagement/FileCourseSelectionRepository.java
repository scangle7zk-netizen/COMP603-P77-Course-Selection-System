package org.example.coursemanagement;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One atomic UTF-8 snapshot for courses, users, timetables and ordered selections. */
public final class FileCourseSelectionRepository extends AbstractSnapshotRepository {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
    private final Path file;
    private byte[] savedBytes;

    public FileCourseSelectionRepository(Path file) throws IOException {
        this.file = file.toAbsolutePath();
        if (Files.notExists(this.file)) {
            if (Files.exists(this.file.getParent())) {
                try (var files = Files.list(this.file.getParent())) {
                    if (files.findAny().isPresent()) {
                        throw new IOException("业务快照缺失但数据目录非空，拒绝重建：" + this.file);
                    }
                }
            }
            publish(seed());
        } else {
            restore(load());
            savedBytes = Files.readAllBytes(this.file);
        }
    }

    @Override
    protected void save(State next) throws IOException {
        if (savedBytes != null && (!Files.isRegularFile(file) || !Arrays.equals(savedBytes, Files.readAllBytes(file)))) {
            throw new IOException("业务快照缺失或运行期间已改变，拒绝覆盖；请恢复文件并重启：" + file);
        }
        var text = JSON.toJson(next) + "\n";
        AtomicFiles.write(file, text);
        savedBytes = text.getBytes(StandardCharsets.UTF_8);
    }

    private State load() throws IOException {
        try {
            var root = JSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
            if (root == null) throw new IllegalArgumentException("空数据");
            if (root.has("version") && root.get("version").toString().equals("1")) return migrate(root);
            fields(root, "version", "courses", "users", "timetables", "selections");
            if (!root.get("version").toString().equals("2")) throw new IllegalArgumentException("不支持的业务格式版本");

            var courses = new ArrayList<Course>();
            for (var element : root.getAsJsonArray("courses")) {
                var row = element.getAsJsonObject();
                fields(row, "name", "teacher");
                courses.add(new Course(text(row.get("name")), text(row.get("teacher"))));
            }
            if (courses.isEmpty()) throw new IllegalArgumentException("课程目录缺失");
            var names = courses.stream().map(Course::name).toList();
            unique(names);

            var users = new ArrayList<User>();
            var keys = new HashSet<List<String>>();
            for (var element : root.getAsJsonArray("users")) {
                var row = element.getAsJsonObject();
                fields(row, "role", "id", "name", "passwordSalt", "passwordHash");
                var user = new User(text(row.get("role")), text(row.get("id")), text(row.get("name")),
                        text(row.get("passwordSalt")), text(row.get("passwordHash")));
                BusinessRules.validateUser(user);
                if (!keys.add(List.of(user.role(), user.id()))) throw new IllegalArgumentException("用户标识重复");
                users.add(user);
            }

            var tables = new ArrayList<Timetable>();
            for (var element : root.getAsJsonArray("timetables")) {
                var row = element.getAsJsonObject();
                fields(row, "id", "entries");
                var entries = new ArrayList<Arrangement>();
                for (var item : row.getAsJsonArray("entries")) {
                    var entry = item.getAsJsonObject();
                    fields(entry, "courseName", "weekday", "startPeriod", "endPeriod", "location");
                    var arrangement = new Arrangement(text(entry.get("courseName")), integer(entry.get("weekday")),
                            integer(entry.get("startPeriod")), integer(entry.get("endPeriod")), text(entry.get("location")));
                    BusinessRules.validateArrangement(arrangement, names);
                    entries.add(arrangement);
                }
                tables.add(new Timetable(text(row.get("id")), entries));
            }
            if (tables.isEmpty()) throw new IllegalArgumentException("课表定义缺失");
            unique(tables.stream().map(Timetable::id).toList());
            return new State(2, List.copyOf(courses), List.copyOf(users), List.copyOf(tables), readSelections(root, names));
        } catch (RuntimeException exception) {
            var reason = exception instanceof com.google.gson.JsonParseException ? "JSON语法或结构无效"
                    : exception instanceof IllegalArgumentException ? exception.getMessage() : "字段类型或结构无效";
            throw new IOException("业务文件损坏/版本不支持，未覆盖：" + file + "；" + reason, exception);
        }
    }

    private State migrate(JsonObject root) throws IOException {
        fields(root, "version", "courses", "selections");
        var names = new ArrayList<String>();
        for (var element : root.getAsJsonArray("courses")) names.add(text(element));
        if (names.isEmpty()) throw new IllegalArgumentException("旧版课程目录缺失");
        unique(names);
        var selections = readSelections(root, names);
        var backup = file.resolveSibling(file.getFileName() + ".v1.bak");
        if (Files.exists(backup)) {
            if (!Arrays.equals(Files.readAllBytes(file), Files.readAllBytes(backup))) {
                throw new IOException("旧版备份不一致，未迁移：" + backup);
            }
        } else Files.copy(file, backup);

        var courses = names.stream().map(name -> new Course(name, name.equals("Java程序设计") ? "示例教师甲"
                : name.equals("数据库基础") ? "示例教师乙" : "旧版未登记教师")).toList();
        var tables = seed().timetables().stream().map(table -> new Timetable(table.id(), table.entries().stream()
                .filter(entry -> names.contains(entry.courseName())).toList())).toList();
        var upgraded = new State(2, courses, List.of(), tables, selections);
        AtomicFiles.write(file, JSON.toJson(upgraded) + "\n");
        return upgraded;
    }

    private static List<CourseSelectionService.Selection> readSelections(JsonObject root, List<String> names) {
        var selections = new ArrayList<CourseSelectionService.Selection>();
        for (var element : root.getAsJsonArray("selections")) {
            var row = element.getAsJsonObject();
            fields(row, "studentId", "courseName");
            var selection = new CourseSelectionService.Selection(text(row.get("studentId")), text(row.get("courseName")));
            if (!names.contains(selection.courseName())) throw new IllegalArgumentException("选课课程未知");
            selections.add(selection);
        }
        return List.copyOf(selections);
    }

    private static State seed() {
        return new State(2, List.of(new Course("Java程序设计", "示例教师甲"), new Course("数据库基础", "示例教师乙")),
                List.of(), List.of(new Timetable("TT-DEMO-01", List.of(
                new Arrangement("Java程序设计", 1, 1, 2, "示例教室101"),
                new Arrangement("数据库基础", 3, 3, 4, "示例教室202"))), new Timetable("TT-EMPTY", List.of())), List.of());
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }

    private static String text(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || blank(value.getAsString())) throw new IllegalArgumentException("文本字段无效");
        return value.getAsString();
    }

    private static int integer(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
                || !value.toString().matches("-?[0-9]+")) throw new IllegalArgumentException("整数无效");
        return Integer.parseInt(value.toString());
    }

    private static void unique(List<String> values) {
        if (new HashSet<>(values).size() != values.size()) throw new IllegalArgumentException("标识重复");
    }

    private static void fields(JsonObject row, String... names) {
        if (row == null || !row.keySet().equals(Set.of(names))) throw new IllegalArgumentException("字段缺失或未知");
    }

}

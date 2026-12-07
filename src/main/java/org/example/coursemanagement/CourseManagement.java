package org.example.coursemanagement;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Entry point and input/output orchestration for the single-process CUI. */
public final class CourseManagement {
    private final ConsoleInput input;
    private final PrintStream output;
    private final AuthenticationService authentication;
    private final ProtectedBusinessService protectedBusiness;
    private AuthenticationService.AuthenticatedUser current;
    private String operation;
    private String target;
    private final UserRegistrationService registrations;
    private final AuditSink audit;

    private CourseManagement(BufferedReader input, PrintStream output, BusinessRepository repository,
                             AuditSink audit) {
        this.input = new ConsoleInput(input, output);
        this.output = output;
        registrations = new UserRegistrationService(repository);
        this.audit = audit;
        authentication = new AuthenticationService(repository);
        protectedBusiness = new ProtectedBusinessService(repository);
    }

    public static void main(String[] args) {
        var output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        try {
            var store = FileDataStore.openDefault();
            run(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)), output,
                    store.business(), store.audit());
        } catch (IOException exception) {
            output.println("无法启动：数据文件加载或初始化失败：" + exception.getMessage());
            output.println("原文件不会自动重置。请备份并修复/恢复完整数据集后重启；新数据集请使用空目录。");
        }
    }

    /** Test seam uses the same authentication and authorization as main. */
    static void run(BufferedReader input, PrintStream output, BusinessRepository repository) {
        run(input, output, repository, (operation, role, actor, target, result) -> { });
    }

    static void run(BufferedReader input, PrintStream output, BusinessRepository repository, AuditSink audit) {
        var cli = new CourseManagement(input, output, repository, audit);
        try {
            cli.loop();
        } catch (ConsoleInput.EndInput end) {
            if (end.eof()) output.println("输入已结束，未完成的输入不提交。");
            output.println("已退出");
        } catch (AuditFailure failure) {
            output.println("已停止本次运行，修复审计文件后再启动。");
        } catch (IOException exception) {
            output.println("输入读取失败，未完成的输入不提交。请检查终端后重新启动。");
            output.println("已退出");
        } finally {
            cli.authentication.logout();
            cli.current = null;
        }
    }

    private void loop() throws IOException {
        output.println("课程管理系统");
        output.println("本地账号模式：注册不自动登录；登录验证已保存账号密码，角色来自该账号。");
        while (true) {
            output.println("1. 学生注册");
            output.println("2. 老师注册");
            output.println("3. 查询课表");
            output.println("4. 手动安排课表");
            output.println("5. 提交一次选课");
            output.println("6. 查询一份选课结果");
            output.println("7. 登录（学生或老师）");
            output.println("8. 注销");
            output.println(current == null ? "当前状态：未登录" : "当前账号：" + current.role() + " / " + current.id());
            output.println("q. 退出程序");
            output.println("任一步：c 取消当前操作返回主菜单；q 退出；命令忽略大小写及两端空白。输入结束（EOF）退出。");
            operation = "UNSPECIFIED";
            target = "UNSPECIFIED";
            try {
                switch (input.command("请输入操作：")) {
                case "" -> output.println("输入不能为空，请重新选择");
                case "1" -> register("STUDENT", "学生", "学号");
                case "2" -> register("TEACHER", "老师", "工号");
                case "3" -> queryTimetable();
                case "4" -> arrange();
                case "5" -> submitSelection();
                case "6" -> querySelections();
                case "7" -> login();
                case "8" -> logout();
                default -> output.println("无效操作，请重新选择");
                }
            } catch (ConsoleInput.CancelOperation cancelled) {
                output.println("已取消当前操作，返回主菜单");
            } catch (ProtectedBusinessService.AccessDeniedException denied) {
                // The business operation was already denied, even if persisting its audit now fails.
                output.println("操作被拒绝：" + denied.getMessage());
                record(operation, target, "DENIED", false);
            }
        }
    }

    private void login() throws IOException {
        if (current != null) {
            output.println("请先注销当前账号后再登录");
            return;
        }
        var choice = input.choice("请选择账号角色（1学生，2老师）：", Set.of("1", "2"),
                "角色选项无效，请输入1或2");
        var id = read("请输入账号标识：");
        var password = read("请输入密码：");
        var role = "1".equals(choice) ? "STUDENT" : "TEACHER";
        var authenticated = authentication.authenticate(role, id, password);
        // Do not install a session before the login audit has been persisted.
        record("LOGIN", id, authenticated.isPresent() ? "SUCCESS" : "REJECTED", false,
                authenticated.orElse(null));
        current = authenticated.orElse(null);
        output.println(current == null ? "登录失败：角色、标识或密码不正确" : "登录成功：" + current.role() + " / " + current.id());
    }

    private void logout() {
        record("LOGOUT", current == null ? "UNSPECIFIED" : current.id(), "SUCCESS", false);
        authentication.logout();
        current = null;
        output.println("已注销");
    }

    private void require(BusinessAuthorization.Operation requested) {
        operation = requested.name();
        protectedBusiness.checkAccess(current, requested, current == null ? null : current.id());
    }

    private String read(String prompt) throws IOException {
        return input.read(prompt);
    }

    private void register(String role, String label, String idLabel) throws IOException {
        var id = read("请输入" + idLabel + "：");
        var name = read("请输入姓名：");
        var password = read("请输入密码：");
        var result = registrations.register(role, id, name, password);
        if (!result.successful()) {
            output.println(label + "注册失败：" + result.message());
            record("REGISTER_" + role, id, result.auditResult(), false);
            return;
        }
        record("REGISTER_" + role, id, result.auditResult(), true);
        output.println(label + "注册成功");
        output.println(idLabel + "：" + id);
        output.println("姓名：" + name);
        output.println("身份：" + label);
    }

    private void arrange() throws IOException {
        require(BusinessAuthorization.Operation.ARRANGE_TIMETABLE);
        var options = protectedBusiness.arrangementOptions(current);
        output.println("可选课表：");
        for (var timetableId : options.timetableIds()) output.println(timetableId);
        var id = read("请输入课表编号：");
        target = id;
        output.println("可选课程（课程名称 | 教师）：");
        for (var course : options.courses()) output.println(course.name() + " | " + course.teacher());
        var course = read("请输入课程名称：");
        var weekday = read("请输入星期（1至7）：");
        var start = read("请输入起始节次：");
        var end = read("请输入结束节次：");
        var location = read("请输入地点：");
        var result = protectedBusiness.arrangeInput(current, id,
                new TimetableArrangementService.Input(course, weekday, start, end, location));
        if (!result.successful()) output.println("课表安排失败：" + result.message());
        record("ARRANGE_TIMETABLE", id, result.auditResult(), result.successful());
        if (result.successful()) {
            var timetable = protectedBusiness.queryTimetable(current, id).orElseThrow();
            output.println("课表安排成功");
            output.println("课表编号：" + timetable.timetableId());
            output.println("课程名称 | 教师 | 星期 | 节次 | 地点");
            // Render the appended entry from the same saved state used by subsequent queries.
            displayEntry(timetable.entries().get(timetable.entries().size() - 1));
        }
    }

    private void queryTimetable() throws IOException {
        require(BusinessAuthorization.Operation.QUERY_TIMETABLE);
        var id = read("请输入课表编号：");
        target = id;
        var result = protectedBusiness.queryTimetable(current, id);
        record("QUERY_TIMETABLE", id, result.isPresent() ? "SUCCESS" : "NOT_FOUND", false);
        if (result.isEmpty()) {
            output.println("课表不存在");
            return;
        }
        var timetable = result.get();
        output.println("课表编号：" + timetable.timetableId());
        if (timetable.entries().isEmpty()) {
            output.println("暂无课程");
            return;
        }
        output.println("课程名称 | 教师 | 星期 | 节次 | 地点");
        for (var entry : timetable.entries()) displayEntry(entry);
    }

    private void displayEntry(TimetableQueryService.Entry entry) {
        output.println(entry.courseName() + " | " + entry.teacher() + " | "
                + entry.weekday() + " | " + entry.periods() + " | " + entry.location());
    }

    private void submitSelection() throws IOException {
        require(BusinessAuthorization.Operation.SUBMIT_SELECTION);
        var courseName = read("请输入课程名称：");
        target = current.id();
        var result = protectedBusiness.submitSelection(current, courseName);
        if (!result.successful()) {
            output.println("选课提交失败：" + result.message());
            record("SUBMIT_SELECTION", courseName, result.auditResult(), false);
            return;
        }
        record("SUBMIT_SELECTION", courseName, "SUCCESS", true);
        output.println("选课提交成功");
        output.println("学号：" + result.studentId());
        output.println("课程名称：" + result.courseName());
    }

    private void querySelections() throws IOException {
        require(BusinessAuthorization.Operation.QUERY_SELECTIONS);
        var entered = read("请输入查询学号（直接回车查询本人）：");
        var studentId = entered.isEmpty() ? current.id() : entered;
        target = studentId;
        var result = protectedBusiness.querySelections(current, studentId).orElseThrow();
        record("QUERY_SELECTIONS", studentId, result.valid() ? "SUCCESS" : "REJECTED", false);
        if (!result.valid()) {
            output.println("输入无效：学号不能为空或仅含空白");
            return;
        }
        output.println("学号：" + studentId);
        if (result.selections().isEmpty()) {
            output.println("暂无选课记录");
            return;
        }
        for (var selection : result.selections()) output.println("课程名称：" + selection.courseName());
    }

    private void record(String operation, String target, String result, boolean businessSaved) {
        record(operation, target, result, businessSaved, current);
    }

    private void record(String operation, String target, String result, boolean businessSaved,
                        AuthenticationService.AuthenticatedUser actor) {
        try {
            audit.append(operation, actor == null ? "UNAUTHENTICATED" : actor.role(),
                    actor == null ? "UNAUTHENTICATED" : actor.id(),
                    target == null || target.isBlank() ? "UNSPECIFIED" : target, result);
        } catch (IOException exception) {
            output.println((businessSaved ? "业务已保存、审计失败：" : "审计失败，本次操作未完整完成：")
                    + exception.getMessage());
            throw new AuditFailure();
        }
    }

    private static final class AuditFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}

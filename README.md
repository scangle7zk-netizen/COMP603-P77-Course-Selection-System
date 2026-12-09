# Course Selection System

COMP603 / ENSE600 Project 2 is a Java Swing course selection and timetable application. It extends the Project 1 command-line system with role-specific dashboards and Apache Derby Embedded persistence.

## Build and run

Use JDK 17 or later and Maven 3.9. Run both commands from this directory.

```shell
mvn clean test
mvn compile exec:java
```

The Maven Wrapper is included. Substitute `mvnw.cmd` on Windows (use `.\mvnw.cmd` in PowerShell) or `./mvnw` on macOS or Linux. The first build downloads the Maven dependencies. Swing requires a graphical desktop.

Derby starts inside the Java process and creates `data/course_management_db/` on first launch. Run from the same directory to reopen the same database. No Derby server, manual schema setup, or standalone JAR files are needed.

## Local demonstration accounts

| Role | Account ID | Password |
| --- | --- | --- |
| Teacher | `T001` | `teacher123` |
| Student | `S001` | `student123` |

The sign-in form can fill either seeded account. Select **Sign in** to start the session. **Register account** creates a separate local account.

## Main workflows

- **Student** — Search the course catalogue, select a course row and enrol. **My enrolments** shows enrolled courses and asks for confirmation before dropping one. The credit bar shows usage against the account limit. **My timetable** shows the schedule by period and day. Its filter switches between all timetables and a single timetable.
- **Teacher** — Add, edit or delete courses and view enrolment rosters from **Courses**. In **Timetables**, choose or create a timetable and add a slot using the course, weekday and period controls. Use **Edit slots** to update or remove an existing slot. **Audit log** shows recent records and supports keyword search.
- **Demo run** — A fresh database starts with `S001` enrolled in `COMP603`. Sign in as that student, search for `COMP610`, enrol and check the credit bar and Tuesday timetable. Sign out, then sign in as the teacher to inspect the roster or audit log. A test or repeated demo may leave different data if you use an existing database.

## Implementation and tests

`CourseManagementGuiApp` opens the Swing interface in `view/`. Views call `CourseManagementController`, which coordinates services and JDBC DAOs. The controller's data change listeners refresh the current dashboard after edits. The service layer controls roles, capacity, credit limits and scheduling conflicts.

The JUnit 4 backend suite covers Derby persistence, account and course operations, enrolment and timetable rules. `CourseManagementGuiTest` drives the Swing controls against a temporary Derby database. It covers student sign-in, searching, enrolment, cancelling and confirming a drop, credits and timetable refresh, and teacher slot creation, editing, deletion and audit search. The window tests skip in headless environments; the backend suite still runs.

# TaskFlow - Smart To-Do Manager (Java 21 + JavaFX + SQLite)

A desktop to-do application written for **MVJ25CS32 - OOPS with Java (AAT-2)**.
The whole interface is built with JavaFX classes in Java code. **No HTML, CSS, FXML, JavaScript or web view is used.**

## Run it

### Option 1 - Maven (recommended)
Requires JDK 21 and Maven.

    mvn javafx:run        # start the application
    mvn test              # run the 33 JUnit tests

### Option 2 - IntelliJ IDEA / Eclipse without Maven
1. Create a Java 17+ project and copy `src/main/java` into it.
2. Add the JavaFX SDK (`javafx-controls`) as a library and add the VM options
   `--module-path <javafx-sdk>/lib --add-modules javafx.controls`.
3. Add the jar `sqlite-jdbc-3.46.1.0.jar` (https://github.com/xerial/sqlite-jdbc/releases) to the classpath.
4. Run the class `taskflow.Main`.

If the SQLite driver is missing, TaskFlow still starts (in-memory mode) and tells you that data will not be saved.

## First minute
* Type `Submit report friday 5pm !high #study @java` in the quick-add bar and press Enter.
* **Tools > Load sample data** fills the app with demo tasks (good for a viva demonstration).
* Drag cards on the **Board**, look at the **Calendar**, **Insights**, **Focus** timer and the **System** tab (live thread monitor).

## Project layout

    taskflow
    +-- Main, TaskFlowApp         application entry (extends javafx.application.Application)
    +-- model                     Entry (abstract) -> Task -> RecurringTask, SubTask, enums, Completable
    +-- exception                 TaskException (checked) + 3 subclasses, TaskNotFoundException (unchecked)
    +-- db                        Repository<T,ID>, JdbcTaskRepository, InMemoryRepository, DatabaseManager
    +-- service                   TaskManager, commands (undo/redo), QuickAddParser, CsvService, filters
    +-- thread                    ReminderThread, NotificationQueue, NotificationDispatcher,
    |                             AutoBackupWorker, PomodoroTimer, ClockThread
    +-- ui                        MainView + Sidebar, TaskList, Detail, Board, Calendar, Stats, Focus, System panels
    +-- util                      DateUtil (static helpers), Validator

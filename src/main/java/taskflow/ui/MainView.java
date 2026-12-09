package taskflow.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import taskflow.exception.TaskException;
import taskflow.model.Task;
import taskflow.service.CsvService;
import taskflow.service.SampleData;
import taskflow.service.SettingsStore;
import taskflow.service.SmartList;
import taskflow.service.Stats;
import taskflow.service.TaskFilter;
import taskflow.service.TaskManager;
import taskflow.thread.AutoBackupWorker;
import taskflow.thread.ClockThread;
import taskflow.thread.Notification;
import taskflow.thread.NotificationDispatcher;
import taskflow.thread.NotificationQueue;
import taskflow.thread.ReminderThread;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The main window. Builds every panel, owns the background threads and implements AppContext
 * so that panels can talk to it. Extending nothing, it simply composes the JavaFX nodes.
 */
public class MainView implements AppContext {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("EEE dd MMM  HH:mm:ss", Locale.ENGLISH);

    private final Stage stage;
    private final TaskManager manager;
    private final SettingsStore settings;
    private final TaskFilter filter = new TaskFilter();
    private final StackPane root = new StackPane();
    private final VBox toastBox = new VBox(8);
    private final List<Refreshable> panels = new ArrayList<>();
    private final Map<String, Thread> threads = new LinkedHashMap<>();

    // threads
    private final NotificationQueue queue = new NotificationQueue(20);
    private final ReminderThread reminder;
    private final NotificationDispatcher dispatcher;
    private final AutoBackupWorker backup;
    private Thread backupThread;
    private ClockThread clock;

    // widgets that are rebuilt with the theme
    private SidebarPanel sidebar;
    private TaskListPanel taskList;
    private DetailPanel detail;
    private BoardPanel board;
    private CalendarPanel calendar;
    private StatsPanel statsPanel;
    private FocusPanel focus;
    private SystemPanel system;
    private TabPane tabs;
    private Label statusLabel;
    private Label clockLabel;
    private Label greeting;
    private HBox chips;
    private ProgressBar overall;
    private Label overallLabel;
    private Button undoBtn;
    private Button redoBtn;
    private MenuItem undoItem;
    private MenuItem redoItem;
    private int alerts = 0;

    public MainView(Stage stage, TaskManager manager, SettingsStore settings) {
        this.stage = stage;
        this.manager = manager;
        this.settings = settings;

        long scanMillis = Long.getLong("taskflow.scanMillis", 5000L);
        long backupMillis = Long.getLong("taskflow.backupMillis", 60000L);
        reminder = new ReminderThread(manager, queue, scanMillis);
        reminder.setLeadMinutes(settings.getInt("leadMinutes", 30));
        dispatcher = new NotificationDispatcher(queue, this::showNotification);
        backup = new AutoBackupWorker(manager, new File("backup", "taskflow-autosave.csv"), backupMillis,
                msg -> Platform.runLater(() -> setStatus(msg)));

        buildUi();
        manager.addListener(this::refreshAll);          // observer: redraw whenever data changes
        refreshAll();
    }

    public StackPane getRoot() { return root; }

    public TabPane getTabs() { return tabs; }

    public TaskListPanel getTaskList() { return taskList; }

    public DetailPanel getDetail() { return detail; }

    // ------------------------------------------------------------------ building

    private void buildUi() {
        panels.clear();
        sidebar = new SidebarPanel(this, filter, this::refreshAll);
        taskList = new TaskListPanel(this, filter, this::refreshAll);
        detail = new DetailPanel(this);
        taskList.setOnSelect(detail::show);
        board = new BoardPanel(this, filter);
        calendar = new CalendarPanel(this);
        statsPanel = new StatsPanel(this);
        focus = new FocusPanel(this, this::registerThread);
        system = new SystemPanel(this, () -> new ArrayList<>(threads.values()), reminder, backup,
                reminder.getLeadMinutes(), minutes -> {
                    reminder.setLeadMinutes(minutes);
                    settings.set("leadMinutes", String.valueOf(minutes));
                });
        panels.add(sidebar);
        panels.add(taskList);
        panels.add(detail);
        panels.add(board);
        panels.add(calendar);
        panels.add(statsPanel);
        panels.add(focus);
        panels.add(system);

        SplitPane split = new SplitPane(taskList, detail);
        split.setDividerPositions(0.62);
        split.setBackground(UiKit.fill(UiKit.PAGE, 0));

        int selectedTab = tabs == null ? 0 : tabs.getSelectionModel().getSelectedIndex();
        tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(new Tab("Tasks", split), new Tab("Board", board), new Tab("Calendar", calendar),
                new Tab("Insights", statsPanel), new Tab("Focus", focus), new Tab("System", system));
        tabs.getSelectionModel().select(Math.max(selectedTab, 0));

        BorderPane layout = new BorderPane();
        layout.setTop(new VBox(buildMenuBar(), buildHeader()));
        layout.setLeft(sidebar);
        layout.setCenter(tabs);
        layout.setBottom(buildStatusBar());
        layout.setBackground(UiKit.fill(UiKit.PAGE, 0));

        toastBox.setAlignment(Pos.BOTTOM_RIGHT);
        toastBox.setPadding(new Insets(0, 18, 46, 0));
        toastBox.setPickOnBounds(false);
        toastBox.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane.setAlignment(toastBox, Pos.BOTTOM_RIGHT);
        root.getChildren().setAll(layout, toastBox);
    }

    private HBox buildHeader() {
        Theme t = UiKit.theme();
        Label logo = UiKit.label("TaskFlow", 24, true, Color.WHITE);
        Label tag = UiKit.label("plan  \u2022  focus  \u2022  finish", 12, false, UiKit.alpha(Color.WHITE, 0.75));
        VBox brand = new VBox(0, logo, tag);
        greeting = UiKit.label("", 14, false, Color.WHITE);
        chips = new HBox(8);
        chips.setAlignment(Pos.CENTER_RIGHT);

        undoBtn = UiKit.button("Undo", UiKit.alpha(Color.WHITE, 0.18));
        redoBtn = UiKit.button("Redo", UiKit.alpha(Color.WHITE, 0.18));
        undoBtn.setOnAction(e -> undo());
        redoBtn.setOnAction(e -> redo());

        HBox header = new HBox(24, brand, greeting, UiKit.spacer(), chips, undoBtn, redoBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 18, 12, 18));
        header.setBackground(UiKit.fill(t.getDark(), 0));
        return header;
    }

    private HBox buildStatusBar() {
        statusLabel = UiKit.label("Ready", 12, false, UiKit.MUTED);
        overall = new ProgressBar(0);
        overall.setPrefWidth(150);
        overall.setPrefHeight(12);
        overallLabel = UiKit.label("0%", 12, true, UiKit.TEXT);
        clockLabel = UiKit.label("", 12, true, UiKit.TEXT);
        Label storage = UiKit.label("Storage: " + manager.getStorageName(), 12, false, UiKit.MUTED);
        HBox bar = new HBox(16, statusLabel, UiKit.spacer(), storage, UiKit.label("Overall", 12, false, UiKit.MUTED),
                overall, overallLabel, clockLabel);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 14, 6, 14));
        bar.setBackground(UiKit.fill(Color.WHITE, 0));
        bar.setBorder(UiKit.leftStripe(Color.TRANSPARENT, 0));
        return bar;
    }

    private MenuBar buildMenuBar() {
        // ---------------- File
        MenuItem newTask = item("New task", "Ctrl+N", () -> newTask(null));
        MenuItem importCsv = item("Import from CSV...", "Ctrl+I", this::importCsv);
        MenuItem exportCsv = item("Export to CSV...", "Ctrl+E", this::exportCsv);
        MenuItem report = item("Export text report...", null, this::exportReport);
        MenuItem backupNow = item("Back up now", "Ctrl+B", this::backupNow);
        MenuItem exit = item("Exit", "Ctrl+Q", () -> stage.close());
        Menu file = new Menu("File", null, newTask, new SeparatorMenuItem(), importCsv, exportCsv, report, backupNow,
                new SeparatorMenuItem(), exit);

        // ---------------- Edit
        undoItem = item("Undo", "Ctrl+Z", this::undo);
        redoItem = item("Redo", "Ctrl+Y", this::redo);
        MenuItem complete = item("Complete selected", "Ctrl+Enter", () -> taskList.completeSelected());
        MenuItem find = item("Find", "Ctrl+F", () -> {
            tabs.getSelectionModel().select(0);
            taskList.getSearchField().requestFocus();
        });
        MenuItem quick = item("Quick add", "Ctrl+L", () -> {
            tabs.getSelectionModel().select(0);
            taskList.getQuickField().requestFocus();
        });
        Menu edit = new Menu("Edit", null, undoItem, redoItem, new SeparatorMenuItem(), complete, find, quick);
        edit.setOnShowing(e -> updateUndoState());

        // ---------------- View
        Menu view = new Menu("View");
        Menu themeMenu = new Menu("Colour theme");
        ToggleGroup group = new ToggleGroup();
        for (Theme t : Theme.values()) {
            RadioMenuItem mi = new RadioMenuItem(t.getLabel());
            mi.setToggleGroup(group);
            mi.setSelected(t == UiKit.theme());
            mi.setOnAction(e -> changeTheme(t));
            themeMenu.getItems().add(mi);
        }
        view.getItems().add(themeMenu);
        view.getItems().add(new SeparatorMenuItem());
        String[] names = {"Tasks", "Board", "Calendar", "Insights", "Focus", "System"};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            view.getItems().add(item("Go to " + names[i], "Ctrl+" + (i + 1), () -> tabs.getSelectionModel().select(index)));
        }

        // ---------------- Tools
        MenuItem sample = item("Load sample data", null, this::loadSample);
        MenuItem clearDone = item("Delete all completed tasks", null, this::clearCompleted);
        MenuItem toggleReminder = item("Suspend / resume reminders", null, () -> {
            if (reminder.isSuspended()) {
                reminder.resumeReminders();
                toast("Reminders resumed");
            } else {
                reminder.suspendReminders();
                toast("Reminders suspended", Notification.Level.WARNING);
            }
            system.update();
        });
        Menu tools = new Menu("Tools", null, sample, clearDone, new SeparatorMenuItem(), toggleReminder);

        // ---------------- Help
        MenuItem syntax = item("Quick-add syntax", "F1", () -> Dialogs.text("Quick-add syntax", syntaxText()));
        MenuItem keys = item("Keyboard shortcuts", null, () -> Dialogs.text("Keyboard shortcuts", shortcutText()));
        MenuItem about = item("About TaskFlow", null, () -> Dialogs.info("About TaskFlow",
                "TaskFlow - Smart To-Do Manager\nJava 21 + JavaFX + SQLite (JDBC)\n\nMVJ25CS32 OOPS with Java - AAT-2"));
        Menu help = new Menu("Help", null, syntax, keys, new SeparatorMenuItem(), about);

        return new MenuBar(file, edit, view, tools, help);
    }

    private MenuItem item(String text, String accelerator, Runnable action) {
        MenuItem mi = new MenuItem(text);
        if (accelerator != null) {
            mi.setAccelerator(KeyCombination.keyCombination(accelerator));
        }
        mi.setOnAction(e -> action.run());
        return mi;
    }

    // ------------------------------------------------------------------ AppContext

    @Override
    public TaskManager manager() {
        return manager;
    }

    @Override
    public void toast(String message, Notification.Level level) {
        runFx(() -> {
            Color c = level == Notification.Level.URGENT ? UiKit.DANGER
                    : level == Notification.Level.WARNING ? Color.web("#FB8C00") : UiKit.theme().getPrimary();
            Label l = UiKit.label(message, 13, false, UiKit.TEXT);
            l.setWrapText(true);
            l.setMaxWidth(340);
            HBox box = new HBox(l);
            box.setPadding(new Insets(10, 16, 10, 14));
            box.setBackground(UiKit.fill(Color.WHITE, 10));
            box.setBorder(UiKit.outline(c, 10, 1.6));
            box.setEffect(new DropShadow(14, 0, 3, UiKit.alpha(Color.BLACK, 0.25)));
            toastBox.getChildren().add(box);
            while (toastBox.getChildren().size() > 3) {          // keep the screen tidy
                toastBox.getChildren().remove(0);
            }
            setStatus(message);

            PauseTransition wait = new PauseTransition(Duration.seconds(4.5));
            FadeTransition fade = new FadeTransition(Duration.millis(500), box);
            fade.setToValue(0);
            fade.setOnFinished(e -> toastBox.getChildren().remove(box));
            wait.setOnFinished(e -> fade.play());
            wait.play();
            box.setOnMouseClicked(e -> toastBox.getChildren().remove(box));
        });
    }

    @Override
    public void showError(Throwable error) {
        runFx(() -> Dialogs.error("Something went wrong", error));
    }

    @Override
    public void openTask(Task task) {
        tabs.getSelectionModel().select(0);
        boolean visible = false;
        for (Task t : taskList.getList().getItems()) {
            visible = visible || t.getId() == task.getId();
        }
        if (!visible) {
            resetFilters();
        }
        taskList.selectById(task.getId());
        detail.show(manager.findById(task.getId()));
        detail.focusTitle();
    }

    @Override
    public void newTask(LocalDate presetDate) {
        tabs.getSelectionModel().select(0);
        taskList.getList().getSelectionModel().clearSelection();
        detail.showNew(presetDate);
        detail.focusTitle();
    }

    @Override
    public void startFocus(Task task) {
        tabs.getSelectionModel().select(4);
        focus.focusOn(task);
    }

    // ------------------------------------------------------------------ refresh

    public void refreshAll() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(this::refreshAll);
            return;
        }
        for (Refreshable r : panels) {
            r.refresh();
        }
        updateHeader();
        updateUndoState();
    }

    private void updateHeader() {
        Stats s = manager.computeStats();
        int hour = LocalDateTime.now().getHour();
        String hello = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
        greeting.setText(hello + "!  " + (s.dueToday == 0 ? "Nothing due today."
                : s.dueToday + (s.dueToday == 1 ? " task is" : " tasks are") + " due today."));
        chips.getChildren().clear();
        if (s.overdue > 0) {
            chips.getChildren().add(headerChip(s.overdue + " overdue", UiKit.DANGER));
        }
        chips.getChildren().add(headerChip(s.pending + s.inProgress + " open", Color.WHITE));
        if (alerts > 0) {
            chips.getChildren().add(headerChip(alerts + " alert(s)", Color.web("#FFB300")));
        }
        overall.setProgress(s.completionRate);
        overallLabel.setText(String.format("%.0f%%", s.completionRate * 100));
    }

    private Label headerChip(String text, Color c) {
        Label l = UiKit.label(text, 12, true, Color.WHITE);
        l.setPadding(new Insets(3, 10, 3, 10));
        l.setBackground(UiKit.fill(c == Color.WHITE ? UiKit.alpha(Color.WHITE, 0.2) : UiKit.alpha(c, 0.85), 12));
        return l;
    }

    private void updateUndoState() {
        boolean canUndo = manager.canUndo();
        boolean canRedo = manager.canRedo();
        undoBtn.setDisable(!canUndo);
        redoBtn.setDisable(!canRedo);
        undoItem.setDisable(!canUndo);
        redoItem.setDisable(!canRedo);
        undoItem.setText(canUndo ? "Undo " + manager.undoLabel() : "Undo");
        redoItem.setText(canRedo ? "Redo " + manager.redoLabel() : "Redo");
    }

    private void setStatus(String text) {
        if (statusLabel != null) {
            statusLabel.setText(text);
        }
    }

    private void runFx(Runnable r) {
        if (Platform.isFxApplicationThread()) {
            r.run();
        } else {
            Platform.runLater(r);
        }
    }

    private void resetFilters() {
        filter.setSmartList(SmartList.ALL);
        filter.setCategory(null);
        filter.setPriority(null);
        filter.setSearch("");
        filter.setHideCompleted(false);
        taskList.getSearchField().clear();
        buildUi();
        refreshAll();
    }

    // ------------------------------------------------------------------ actions

    private void undo() {
        try {
            String label = manager.undo();
            if (label != null) {
                toast("Undid: " + label);
            }
        } catch (TaskException e) {
            showError(e);
        }
    }

    private void redo() {
        try {
            String label = manager.redo();
            if (label != null) {
                toast("Redid: " + label);
            }
        } catch (TaskException e) {
            showError(e);
        }
    }

    private void changeTheme(Theme t) {
        focus.stopTimer(true);
        UiKit.setTheme(t);
        settings.set("theme", t.name());
        buildUi();
        refreshAll();
        toast("Theme changed to " + t.getLabel());
    }

    private File chooseFile(boolean save, String title, String name, String extension) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(extension.toUpperCase() + " files", "*." + extension));
        if (save) {
            fc.setInitialFileName(name);
            return fc.showSaveDialog(stage);
        }
        return fc.showOpenDialog(stage);
    }

    private void importCsv() {
        File f = chooseFile(false, "Import tasks", null, "csv");
        if (f == null) {
            return;
        }
        try {
            CsvService.ImportResult result = CsvService.importCsv(f);
            int added = manager.importTasks(result.tasks);
            String msg = added + " task(s) imported, " + (result.tasks.size() - added) + " duplicate(s) skipped.";
            if (!result.errors.isEmpty()) {
                msg += "\n\n" + result.errors.size() + " line(s) were ignored:\n" + String.join("\n", result.errors);
            }
            Dialogs.info("Import finished", msg);
        } catch (IOException e) {
            Dialogs.error("Could not read the file", e);
        } catch (TaskException e) {
            Dialogs.error("Import failed - nothing was changed", e);
        }
    }

    private void exportCsv() {
        File f = chooseFile(true, "Export tasks", "taskflow-tasks.csv", "csv");
        if (f == null) {
            return;
        }
        try {
            CsvService.exportCsv(f, manager.getAll());
            toast("Exported to " + f.getName());
        } catch (IOException e) {
            Dialogs.error("Could not write the file", e);
        }
    }

    private void exportReport() {
        File f = chooseFile(true, "Export report", "taskflow-report.txt", "txt");
        if (f == null) {
            return;
        }
        try {
            CsvService.exportReport(f, manager.getAll(), manager.computeStats());
            toast("Report saved to " + f.getName());
        } catch (IOException e) {
            Dialogs.error("Could not write the file", e);
        }
    }

    private void backupNow() {
        File f = new File("backup", "taskflow-backup-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv");
        try {
            f.getParentFile().mkdirs();
            CsvService.exportCsv(f, manager.getAll());
            toast("Backup written to " + f.getPath());
        } catch (IOException e) {
            Dialogs.error("Backup failed", e);
        }
    }

    public void loadSample() {
        try {
            int n = manager.importTasks(SampleData.create());
            toast(n + " sample tasks added", Notification.Level.INFO);
        } catch (TaskException e) {
            showError(e);
        }
    }

    private void clearCompleted() {
        List<Task> done = new ArrayList<>();
        for (Task t : manager.getAll()) {
            if (t.isCompleted()) {
                done.add(t);
            }
        }
        if (done.isEmpty()) {
            toast("There are no completed tasks.");
            return;
        }
        if (Dialogs.confirm("Delete completed", "Delete " + done.size() + " completed task(s)?")) {
            try {
                manager.delete(done);
                toast("Deleted " + done.size() + " tasks - Ctrl+Z to undo");
            } catch (TaskException e) {
                showError(e);
            }
        }
    }

    private void showNotification(Notification n) {
        alerts++;
        toast(n.getTitle() + ": " + n.getMessage(), n.getLevel());
        updateHeader();
    }

    private String syntaxText() {
        return "Type a sentence in the quick-add bar:\n\n"
                + "  Submit DBMS record friday 5pm !high #study @lab\n\n"
                + "Dates : today, tomorrow, next week, monday..sunday, in 3 days, 15/12\n"
                + "Times : 6pm, 6:30pm, 18:30\n"
                + "Priority : !low !medium !high !critical\n"
                + "Category : #work #study #personal #health #finance #shopping #other\n"
                + "Tags : @java   Repeat : daily, weekly, monthly";
    }

    private String shortcutText() {
        return "Ctrl+N   New task          Ctrl+L   Quick add\n"
                + "Ctrl+F   Search            Ctrl+Z / Ctrl+Y   Undo / Redo\n"
                + "Ctrl+1..6   Switch tab     Space   Complete / reopen selected task\n"
                + "Delete   Delete selected   Double-click   Edit task\n"
                + "Ctrl+I / Ctrl+E   Import / export CSV     Ctrl+B   Backup now\n"
                + "Board: drag cards between columns";
    }

    // ------------------------------------------------------------------ threads

    /** Called by FocusPanel when it starts a Pomodoro thread. */
    private void registerThread(String name, Thread t) {
        threads.put(name, t);
    }

    /** Starts the background threads (start() makes the JVM call each thread's run()). */
    public void startThreads() {
        threads.put(reminder.getName(), reminder);
        threads.put(dispatcher.getName(), dispatcher);
        backupThread = backup.start();
        threads.put(backupThread.getName(), backupThread);
        clock = new ClockThread(now -> {
            clockLabel.setText(now.format(CLOCK));
            system.update();
        });
        threads.put(clock.getName(), clock);
        reminder.start();
        dispatcher.start();
        clock.start();
    }

    /**
     * Stops every thread cleanly: ask it to stop, then join() so we wait until it has really
     * finished, and report isAlive().
     */
    public void shutdown() {
        focus.stopTimer(false);
        try {
            File auto = new File("backup", "taskflow-autosave.csv");
            auto.getParentFile().mkdirs();
            CsvService.exportCsv(auto, manager.getAll());
        } catch (IOException e) {
            System.err.println("Final backup failed: " + e.getMessage());
        }
        reminder.stopReminders();
        dispatcher.shutdown();
        backup.stop();
        backupThread.interrupt();
        clock.shutdown();
        for (Thread t : new ArrayList<>(threads.values())) {
            try {
                t.join(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.out.println("[shutdown] " + t.getName() + " alive=" + t.isAlive() + " state=" + t.getState());
        }
    }

    public void showWelcomeIfEmpty() {
        if (manager.size() == 0 && !settings.getBoolean("welcomeSeen", false)) {
            toast("Welcome to TaskFlow! Type a task above, or use Tools > Load sample data.");
            settings.set("welcomeSeen", Boolean.toString(true));
        }
    }
}

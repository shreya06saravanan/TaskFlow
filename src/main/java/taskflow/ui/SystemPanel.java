package taskflow.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import taskflow.thread.AutoBackupWorker;
import taskflow.thread.Notification;
import taskflow.thread.ReminderThread;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Shows what the background threads are doing: name, State (NEW / RUNNABLE / WAITING /
 * TIMED_WAITING ...), priority and isAlive(). Also lets the user suspend / resume the
 * reminder thread and shows the activity log.
 */
public class SystemPanel extends VBox implements Refreshable {

    private final AppContext ctx;
    private final Supplier<List<Thread>> threads;
    private final ReminderThread reminder;
    private final AutoBackupWorker backup;
    private final TableView<Thread> table = new TableView<>();
    private final Label reminderState = UiKit.label("", 13, true, UiKit.TEXT);
    private final Label leadLabel = UiKit.label("", 12, false, UiKit.MUTED);
    private final Label backupLabel = UiKit.muted("");
    private final ListView<String> log = new ListView<>();
    private final Button toggleBtn = UiKit.button("Suspend reminders");

    public SystemPanel(AppContext ctx, Supplier<List<Thread>> threads, ReminderThread reminder,
                       AutoBackupWorker backup, int initialLead, java.util.function.IntConsumer onLeadChanged) {
        this.ctx = ctx;
        this.threads = threads;
        this.reminder = reminder;
        this.backup = backup;
        setPadding(new Insets(14));
        setSpacing(12);
        setBackground(UiKit.fill(UiKit.PAGE, 0));

        // ---- thread table
        addColumn("Thread", 230, t -> t.getName());
        addColumn("State", 140, t -> t.getState().toString());          // Thread.State enumeration
        addColumn("Priority", 80, t -> String.valueOf(t.getPriority()));
        addColumn("Alive", 70, t -> t.isAlive() ? "yes" : "no");
        addColumn("Daemon", 80, t -> t.isDaemon() ? "yes" : "no");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(215);
        table.setMinHeight(215);
        table.setPlaceholder(UiKit.muted("No threads"));
        VBox threadCard = UiKit.card(8);
        threadCard.getChildren().addAll(UiKit.heading("Background threads"),
                UiKit.muted("Live view of every thread TaskFlow starts. Updated once a second by the Clock thread."), table);

        // ---- reminder controls
        toggleBtn.setOnAction(e -> {
            if (reminder.isSuspended()) {
                reminder.resumeReminders();
                ctx.toast("Reminders resumed");
            } else {
                reminder.suspendReminders();
                ctx.toast("Reminders suspended", Notification.Level.WARNING);
            }
            update();
        });
        Button resend = UiKit.ghost("Send reminders again");
        resend.setOnAction(e -> {
            reminder.forgetNotified();
            ctx.toast("The reminder thread will notify you again on its next scan");
        });
        Slider lead = new Slider(5, 240, initialLead);
        lead.setMajorTickUnit(55);
        lead.setBlockIncrement(5);
        lead.setPrefWidth(260);
        leadLabel.setText("Remind me " + initialLead + " minutes before a timed task");
        lead.valueProperty().addListener((obs, old, now) -> {
            int minutes = now.intValue();
            leadLabel.setText("Remind me " + minutes + " minutes before a timed task");
            onLeadChanged.accept(minutes);
        });
        HBox controls = new HBox(10, toggleBtn, resend);
        controls.setAlignment(Pos.CENTER_LEFT);
        VBox reminderCard = UiKit.card(8);
        reminderCard.getChildren().addAll(UiKit.heading("Reminders"), reminderState, controls, leadLabel, lead, backupLabel);

        // ---- activity log
        log.setPlaceholder(UiKit.muted("Nothing has happened yet."));
        VBox.setVgrow(log, Priority.ALWAYS);
        VBox logCard = UiKit.card(8);
        logCard.getChildren().addAll(UiKit.heading("Activity log"), log);
        VBox.setVgrow(logCard, Priority.ALWAYS);

        HBox top = new HBox(12, threadCard, reminderCard);
        HBox.setHgrow(threadCard, Priority.ALWAYS);
        reminderCard.setPrefWidth(380);
        getChildren().addAll(top, logCard);
        update();
    }

    private void addColumn(String title, double width, java.util.function.Function<Thread, String> getter) {
        TableColumn<Thread, String> col = new TableColumn<>(title);
        col.setCellValueFactory(c -> new SimpleStringProperty(getter.apply(c.getValue())));
        col.setPrefWidth(width);
        table.getColumns().add(col);
    }

    /** Called every second by the clock thread (through the UI thread). */
    public void update() {
        List<Thread> now = new ArrayList<>(threads.get());
        if (!now.equals(table.getItems())) {
            table.getItems().setAll(now);
        } else {
            table.refresh();
        }
        reminderState.setText(reminder.isSuspended()
                ? "Reminder thread: SUSPENDED (waiting on a lock)"
                : "Reminder thread: running  -  " + reminder.getScans() + " scans so far");
        toggleBtn.setText(reminder.isSuspended() ? "Resume reminders" : "Suspend reminders");
        backupLabel.setText("Auto-backup thread (lowest priority) has written " + backup.getBackups() + " backup(s).");
        backupLabel.setWrapText(true);
    }

    @Override
    public void refresh() {
        log.getItems().setAll(ctx.manager().getActivity());
        update();
    }
}

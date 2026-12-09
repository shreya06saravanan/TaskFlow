package taskflow.ui;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Spinner;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import taskflow.exception.TaskException;
import taskflow.model.Task;
import taskflow.thread.Notification;
import taskflow.thread.PomodoroTimer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Pomodoro focus timer. Every session runs on its own Thread (PomodoroTimer is a Runnable).
 * The thread calls back with the remaining seconds; Platform.runLater moves the drawing
 * to the JavaFX Application Thread.
 */
public class FocusPanel extends VBox implements Refreshable {

    /** Seconds in one "minute" of the timer. 60 normally; tests may lower it with -Dtaskflow.secondsPerMinute=2 */
    private static final int SECONDS_PER_MINUTE = Integer.getInteger("taskflow.secondsPerMinute", 60);

    private final AppContext ctx;
    private final BiConsumer<String, Thread> threadRegistry;
    private final Canvas ring = new Canvas(280, 280);
    private final Label clock = UiKit.label("25:00", 46, true, UiKit.TEXT);
    private final Label phaseLabel = UiKit.label("READY", 14, true, UiKit.MUTED);
    private final Label taskLine = UiKit.label("", 12, false, UiKit.MUTED);
    private final ComboBox<Task> taskBox = new ComboBox<>();
    private final Spinner<Integer> focusMinutes = new Spinner<>(1, 120, 25);
    private final Spinner<Integer> breakMinutes = new Spinner<>(1, 30, 5);
    private final Button startBtn = UiKit.button("Start focus");
    private final Button pauseBtn = UiKit.ghost("Pause");
    private final Button stopBtn = UiKit.ghost("Stop");
    private final Label sessionsLabel = UiKit.muted("Sessions completed today: 0");
    private final VBox leaderboard = UiKit.card(6);

    private PomodoroTimer timer;
    private Thread thread;
    private int sessions = 0;
    private int currentTotal = 25 * 60;
    private int currentRemaining = 25 * 60;
    private Color ringColor = UiKit.theme().getPrimary();

    public FocusPanel(AppContext ctx, BiConsumer<String, Thread> threadRegistry) {
        this.ctx = ctx;
        this.threadRegistry = threadRegistry;
        setPadding(new Insets(14));
        setSpacing(14);
        setBackground(UiKit.fill(UiKit.PAGE, 0));

        taskBox.setPromptText("Choose the task you will work on (optional)");
        taskBox.setPrefWidth(340);
        taskBox.setCellFactory(lv -> new TaskNameCell());
        taskBox.setButtonCell(new TaskNameCell());
        focusMinutes.setEditable(true);
        breakMinutes.setEditable(true);
        focusMinutes.setPrefWidth(90);
        breakMinutes.setPrefWidth(90);

        startBtn.setOnAction(e -> startFocus());
        pauseBtn.setOnAction(e -> togglePause());
        stopBtn.setOnAction(e -> stopTimer(true));
        pauseBtn.setDisable(true);
        stopBtn.setDisable(true);

        StackPane dial = new StackPane(ring, new VBox(2, clock, phaseLabel));
        ((VBox) dial.getChildren().get(1)).setAlignment(Pos.CENTER);
        HBox buttons = new HBox(10, startBtn, pauseBtn, stopBtn);
        buttons.setAlignment(Pos.CENTER);
        HBox setup = new HBox(10, UiKit.label("Focus"), focusMinutes, UiKit.label("min     Break"), breakMinutes, UiKit.label("min"));
        setup.setAlignment(Pos.CENTER);

        VBox left = UiKit.card(12);
        left.setAlignment(Pos.CENTER);
        left.setPadding(new Insets(20));
        left.getChildren().addAll(UiKit.heading("Focus timer"), taskBox, dial, taskLine, buttons, setup, sessionsLabel);
        left.setPrefWidth(430);

        leaderboard.setPrefWidth(380);
        HBox both = new HBox(14, left, leaderboard);
        getChildren().addAll(both);
        draw();
    }

    /** A cell that shows only the title (used by the ComboBox). */
    private static class TaskNameCell extends ListCell<Task> {
        @Override
        protected void updateItem(Task t, boolean empty) {
            super.updateItem(t, empty);
            setText(empty || t == null ? null : t.getTitle());
        }
    }

    // ------------------------------------------------------------------ control

    /** Called from the main window when the user picks "Start focus session" on a task. */
    public void focusOn(Task task) {
        refresh();
        for (Task t : taskBox.getItems()) {
            if (t.getId() == task.getId()) {
                taskBox.setValue(t);
            }
        }
    }

    private void startFocus() {
        if (timer != null) {
            return;
        }
        begin(PomodoroTimer.Phase.FOCUS, focusMinutes.getValue());
    }

    private void begin(PomodoroTimer.Phase phase, int minutes) {
        int seconds = minutes * SECONDS_PER_MINUTE;
        final Task chosen = taskBox.getValue();
        currentTotal = seconds;
        currentRemaining = seconds;
        ringColor = phase == PomodoroTimer.Phase.FOCUS ? UiKit.theme().getPrimary() : UiKit.SUCCESS;
        phaseLabel.setText(phase.getLabel().toUpperCase());
        taskLine.setText(chosen != null && phase == PomodoroTimer.Phase.FOCUS ? "Working on: " + shorten(chosen.getTitle()) : "");

        timer = new PomodoroTimer(phase, seconds,
                remaining -> Platform.runLater(() -> {           // runs on the timer thread -> hop to the UI thread
                    currentRemaining = remaining;
                    draw();
                }),
                () -> Platform.runLater(() -> finished(phase, minutes, chosen)));
        thread = new Thread(timer, "Pomodoro-Thread");
        thread.setPriority(Thread.NORM_PRIORITY);
        thread.start();
        threadRegistry.accept("Pomodoro-Thread", thread);
        startBtn.setDisable(true);
        pauseBtn.setDisable(false);
        stopBtn.setDisable(false);
        pauseBtn.setText("Pause");
    }

    private void finished(PomodoroTimer.Phase phase, int minutes, Task chosen) {
        timer = null;
        if (phase == PomodoroTimer.Phase.FOCUS) {
            sessions++;
            sessionsLabel.setText("Sessions completed today: " + sessions);
            if (chosen != null) {
                try {
                    ctx.manager().addFocusMinutes(chosen.getId(), minutes);
                } catch (TaskException e) {
                    ctx.showError(e);
                }
            }
            ctx.toast("Focus session complete! Time for a " + breakMinutes.getValue() + " minute break.", Notification.Level.INFO);
            begin(PomodoroTimer.Phase.BREAK, breakMinutes.getValue());
        } else {
            ctx.toast("Break over - ready for another round?", Notification.Level.INFO);
            reset();
        }
    }

    private void togglePause() {
        if (timer == null) {
            return;
        }
        if (timer.isPaused()) {
            timer.resume();
            pauseBtn.setText("Pause");
        } else {
            timer.pause();
            pauseBtn.setText("Resume");
        }
    }

    /** Stops the running thread. Time already focused is credited when a focus phase is stopped. */
    public void stopTimer(boolean credit) {
        if (timer == null) {
            return;
        }
        PomodoroTimer t = timer;
        timer = null;
        int minutesDone = t.elapsedSeconds() / SECONDS_PER_MINUTE;
        Task chosen = taskBox.getValue();
        t.cancel();
        if (thread != null) {
            thread.interrupt();
        }
        if (credit && t.getPhase() == PomodoroTimer.Phase.FOCUS && chosen != null && minutesDone > 0) {
            try {
                ctx.manager().addFocusMinutes(chosen.getId(), minutesDone);
                ctx.toast("Credited " + minutesDone + " min to \"" + chosen.getTitle() + "\"");
            } catch (TaskException e) {
                ctx.showError(e);
            }
        }
        reset();
    }

    private void reset() {
        startBtn.setDisable(false);
        pauseBtn.setDisable(true);
        stopBtn.setDisable(true);
        pauseBtn.setText("Pause");
        phaseLabel.setText("READY");
        taskLine.setText("");
        currentTotal = focusMinutes.getValue() * SECONDS_PER_MINUTE;
        currentRemaining = currentTotal;
        ringColor = UiKit.theme().getPrimary();
        draw();
    }

    public Thread getThread() { return thread; }

    // ------------------------------------------------------------------ drawing

    private void draw() {
        clock.setText(String.format("%02d:%02d", currentRemaining / 60, currentRemaining % 60));
        GraphicsContext g = ring.getGraphicsContext2D();
        g.clearRect(0, 0, ring.getWidth(), ring.getHeight());
        double pad = 18;
        double size = ring.getWidth() - 2 * pad;
        g.setLineWidth(16);
        g.setStroke(Color.web("#E6EAF0"));
        g.strokeOval(pad, pad, size, size);
        double fraction = currentTotal == 0 ? 0 : (double) currentRemaining / currentTotal;
        g.setStroke(ringColor);
        g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        g.strokeArc(pad, pad, size, size, 90, -360 * fraction, ArcType.OPEN);
    }

    private static String shorten(String s) {
        return s.length() > 22 ? s.substring(0, 21) + "..." : s;
    }

    @Override
    public void refresh() {
        Task keep = taskBox.getValue();
        List<Task> open = new ArrayList<>();
        for (Task t : ctx.manager().getAll()) {
            if (!t.isCompleted()) {
                open.add(t);
            }
        }
        taskBox.setItems(FXCollections.observableArrayList(open));
        if (keep != null) {
            for (Task t : open) {
                if (t.getId() == keep.getId()) {
                    taskBox.setValue(t);
                }
            }
        }
        // ---- leaderboard: tasks sorted by focus time
        List<Task> all = ctx.manager().getAll();
        all.sort((a, b) -> Integer.compare(b.getFocusMinutes(), a.getFocusMinutes()));
        leaderboard.getChildren().setAll(UiKit.heading("Where your focus time went"));
        int shown = 0;
        for (Task t : all) {
            if (t.getFocusMinutes() <= 0 || shown == 6) {
                break;
            }
            HBox row = new HBox(8, UiKit.label(shorten(t.getTitle())), UiKit.spacer(),
                    UiKit.label(t.getFocusMinutes() + " min", 13, true, UiKit.theme().getPrimary()));
            leaderboard.getChildren().add(row);
            shown++;
        }
        if (shown == 0) {
            leaderboard.getChildren().add(UiKit.muted("No focus time recorded yet. Choose a task and press Start focus."));
        }
        if (timer == null) {
            reset();
        }
    }
}

package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.model.Task;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Month view. Tasks are grouped by due date in a HashMap<LocalDate, List<Task>>. */
public class CalendarPanel extends VBox implements Refreshable {

    private final AppContext ctx;
    private final GridPane grid = new GridPane();
    private final Label monthLabel = UiKit.heading("");
    private final Label dayTitle = UiKit.label("", 14, true, UiKit.TEXT);
    private final ListView<Task> dayList = new ListView<>();
    private YearMonth month = YearMonth.now();
    private LocalDate selected = LocalDate.now();

    public CalendarPanel(AppContext ctx) {
        this.ctx = ctx;
        setPadding(new Insets(14));
        setSpacing(10);
        setBackground(UiKit.fill(UiKit.PAGE, 0));

        Button prev = UiKit.ghost("\u25C0");
        Button next = UiKit.ghost("\u25B6");
        Button today = UiKit.ghost("Today");
        prev.setOnAction(e -> { month = month.minusMonths(1); refresh(); });
        next.setOnAction(e -> { month = month.plusMonths(1); refresh(); });
        today.setOnAction(e -> { month = YearMonth.now(); selected = LocalDate.now(); refresh(); });
        monthLabel.setMinWidth(190);
        monthLabel.setAlignment(Pos.CENTER);
        HBox nav = new HBox(8, prev, monthLabel, next, today);
        nav.setAlignment(Pos.CENTER_LEFT);

        for (int i = 0; i < 7; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7);
            cc.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(cc);
        }
        grid.setHgap(5);
        grid.setVgap(5);

        dayList.setPrefHeight(130);
        dayList.setMinHeight(130);
        dayList.setCellFactory(lv -> new javafx.scene.control.ListCell<Task>() {
            @Override
            protected void updateItem(Task t, boolean empty) {
                super.updateItem(t, empty);
                setText(empty || t == null ? null : (t.isCompleted() ? "\u2713  " : "\u25CB  ") + t.getTitle()
                        + (t.getDueTime() == null ? "" : "   " + t.getDueTime()) + "   [" + t.getPriority() + "]");
            }
        });
        dayList.setOnMouseClicked(e -> {
            Task t = dayList.getSelectionModel().getSelectedItem();
            if (t != null && e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                ctx.openTask(t);
            }
        });
        dayList.setPlaceholder(UiKit.muted("No tasks on this day."));
        Button addOnDay = UiKit.button("Add task on this day");
        addOnDay.setOnAction(e -> ctx.newTask(selected));
        HBox dayHead = new HBox(10, dayTitle, UiKit.spacer(), addOnDay);
        dayHead.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(grid, Priority.ALWAYS);
        getChildren().addAll(nav, grid, dayHead, dayList);
    }

    @Override
    public void refresh() {
        monthLabel.setText(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear());
        Map<LocalDate, List<Task>> byDate = new HashMap<>();
        for (Task t : ctx.manager().getAll()) {
            if (t.getDueDate() != null) {
                byDate.computeIfAbsent(t.getDueDate(), d -> new ArrayList<>()).add(t);
            }
        }
        grid.getChildren().clear();
        String[] names = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        for (int c = 0; c < 7; c++) {
            Label h = UiKit.label(names[c], 12, true, UiKit.MUTED);
            h.setMaxWidth(Double.MAX_VALUE);
            h.setAlignment(Pos.CENTER);
            grid.add(h, c, 0);
        }
        LocalDate first = month.atDay(1);
        int offset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();     // 0 for Monday
        LocalDate cursor = first.minusDays(offset);
        LocalDate today = LocalDate.now();
        int rows = (offset + month.lengthOfMonth() + 6) / 7;          // 4, 5 or 6 week rows
        for (int row = 1; row <= rows; row++) {
            for (int col = 0; col < 7; col++) {
                grid.add(buildDay(cursor, byDate.getOrDefault(cursor, new ArrayList<>()), today), col, row);
                cursor = cursor.plusDays(1);
            }
        }
        showDay(selected, byDate.getOrDefault(selected, new ArrayList<>()));
    }

    private VBox buildDay(LocalDate date, List<Task> items, LocalDate today) {
        boolean inMonth = YearMonth.from(date).equals(month);
        boolean isToday = date.equals(today);
        boolean isSelected = date.equals(selected);
        Label num = UiKit.label(String.valueOf(date.getDayOfMonth()), 12, isToday || isSelected,
                isToday ? Color.WHITE : inMonth ? UiKit.TEXT : Color.web("#B5BDC7"));
        if (isToday) {
            num.setBackground(UiKit.fill(UiKit.theme().getPrimary(), 10));
            num.setPadding(new Insets(0, 6, 0, 6));
        }
        VBox cell = new VBox(3, num);
        cell.setPadding(new Insets(5));
        cell.setMinHeight(64);
        cell.setBackground(UiKit.fill(inMonth ? Color.WHITE : UiKit.alpha(Color.WHITE, 0.5), 8));
        cell.setBorder(UiKit.outline(isSelected ? UiKit.theme().getPrimary() : UiKit.LINE, 8, isSelected ? 2 : 1));
        int shown = 0;
        for (Task t : items) {
            if (shown == 2) {
                cell.getChildren().add(UiKit.label("+" + (items.size() - 2) + " more", 10, false, UiKit.MUTED));
                break;
            }
            Color c = UiKit.color(t.getPriority().getHex());
            Label chip = UiKit.label(t.getTitle(), 10, false, t.isCompleted() ? UiKit.MUTED : c.darker());
            chip.setMaxWidth(Double.MAX_VALUE);
            chip.setBackground(UiKit.fill(UiKit.alpha(c, 0.16), 5));
            chip.setPadding(new Insets(1, 4, 1, 4));
            cell.getChildren().add(chip);
            shown++;
        }
        cell.setOnMouseClicked(e -> {
            selected = date;
            if (!YearMonth.from(date).equals(month)) {
                month = YearMonth.from(date);
            }
            refresh();
            if (e.getClickCount() == 2) {
                ctx.newTask(date);
            }
        });
        return cell;
    }

    private void showDay(LocalDate date, List<Task> items) {
        dayTitle.setText(date.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.ENGLISH))
                + "  -  " + items.size() + " task(s)");
        dayList.getItems().setAll(items);
    }
}

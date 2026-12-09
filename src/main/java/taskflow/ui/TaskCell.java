package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import taskflow.model.Recurrence;
import taskflow.model.Task;

import java.util.function.Consumer;

import static taskflow.util.DateUtil.friendly;

/**
 * Custom list row. Extends ListCell and OVERRIDES updateItem() - JavaFX calls it whenever
 * the cell must show a different task (method overriding + polymorphism, Module III).
 */
public class TaskCell extends ListCell<Task> {

    private final Consumer<Task> onToggle;

    public TaskCell(Consumer<Task> onToggle) {
        this.onToggle = onToggle;
    }

    @Override
    protected void updateItem(Task task, boolean empty) {
        super.updateItem(task, empty);
        if (empty || task == null) {
            setGraphic(null);
            setText(null);
            return;
        }
        setText(null);

        Region stripe = new Region();
        stripe.setMinWidth(5);
        stripe.setMaxWidth(5);
        stripe.setBackground(UiKit.fill(UiKit.color(task.getPriority().getHex()), 3));

        CheckBox box = new CheckBox();
        box.setSelected(task.isCompleted());
        box.setOnAction(e -> onToggle.accept(task));

        Text title = new Text(task.getTitle());
        title.setFont(UiKit.bold(14));
        title.setFill(task.isCompleted() ? UiKit.MUTED : UiKit.TEXT);
        title.setStrikethrough(task.isCompleted());

        HBox meta = new HBox(6);
        meta.setAlignment(Pos.CENTER_LEFT);
        Color cat = UiKit.color(task.getCategory().getHex());
        meta.getChildren().add(UiKit.chip(task.getCategory().getLabel(), cat));
        meta.getChildren().add(UiKit.chip(task.getPriority().getLabel(), UiKit.color(task.getPriority().getHex())));
        if (task.getStatus() == taskflow.model.Status.IN_PROGRESS) {
            meta.getChildren().add(UiKit.chip("In progress", UiKit.theme().getPrimary()));
        }
        if (task.getRecurrence() != Recurrence.NONE) {
            meta.getChildren().add(UiKit.label("\u21BB " + task.getRecurrence().name().toLowerCase(), 11, false, UiKit.MUTED));
        }
        if (task.totalSubTasks() > 0) {
            meta.getChildren().add(UiKit.label("\u2713 " + task.doneSubTasks() + "/" + task.totalSubTasks(), 11, false, UiKit.MUTED));
        }
        if (task.getFocusMinutes() > 0) {
            meta.getChildren().add(UiKit.label(task.getFocusMinutes() + " min focus", 11, false, UiKit.MUTED));
        }
        for (String tag : task.getTags()) {
            meta.getChildren().add(UiKit.label("#" + tag, 11, false, UiKit.MUTED));
        }

        VBox info = new VBox(4, title, meta);
        info.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label due = new Label();
        if (task.getDueDate() != null) {
            String when = friendly(task.getDueDate());
            if (task.getDueTime() != null) {
                when += "  " + task.getDueTime();
            }
            due.setText(when);
            due.setFont(UiKit.bold(12));
            due.setTextFill(task.isOverdue() ? UiKit.DANGER : UiKit.MUTED);
        }
        VBox right = new VBox(due);
        right.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(10, stripe, box, info, right);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(7, 10, 7, 4));
        if (task.isOverdue()) {
            row.setBackground(UiKit.fill(UiKit.alpha(UiKit.DANGER, 0.07), 8));
        }
        setGraphic(row);
    }
}

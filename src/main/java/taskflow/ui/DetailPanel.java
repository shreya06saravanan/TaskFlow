package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.exception.InvalidTaskException;
import taskflow.exception.TaskException;
import taskflow.model.Category;
import taskflow.model.Recurrence;
import taskflow.model.Status;
import taskflow.model.SubTask;
import taskflow.model.Task;
import taskflow.thread.Notification;
import taskflow.util.DateUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Right-hand editor. Used both to create a task (current == null) and to edit one.
 * Contains a TreeView that shows the recursive sub-task checklist.
 */
public class DetailPanel extends ScrollPane implements Refreshable {

    private final AppContext ctx;
    private final Label modeLabel = UiKit.heading("New task");
    private final Label infoLabel = UiKit.muted("");
    private final Label errorLabel = UiKit.label("", 12, true, UiKit.DANGER);

    private final TextField titleField = new TextField();
    private final TextArea notesArea = new TextArea();
    private final ComboBox<Category> categoryBox = new ComboBox<>();
    private final ToggleGroup priorityGroup = new ToggleGroup();
    private final ComboBox<Status> statusBox = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker();
    private final TextField timeField = new TextField();
    private final ComboBox<Recurrence> recurrenceBox = new ComboBox<>();
    private final TextField tagsField = new TextField();

    private final TreeView<SubTask> tree = new TreeView<>();
    private final TextField subField = new TextField();
    private final ProgressBar subProgress = new ProgressBar(0);
    private final Label subLabel = UiKit.muted("");
    private final VBox subBox;

    private final Button saveBtn = UiKit.button("Save");
    private final Button doneBtn = UiKit.ghost("Mark complete");
    private final Button focusBtn = UiKit.ghost("Focus");
    private final Button deleteBtn = UiKit.button("Delete", UiKit.DANGER);

    private Task current;          // null while creating a new task

    public DetailPanel(AppContext ctx) {
        this.ctx = ctx;
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setBackground(UiKit.fill(UiKit.PAGE, 0));
        setBorder(null);

        categoryBox.getItems().addAll(Category.values());
        statusBox.getItems().addAll(Status.values());
        recurrenceBox.getItems().addAll(Recurrence.values());
        for (ComboBox<?> box : List.of(categoryBox, statusBox, recurrenceBox)) {
            box.setMaxWidth(Double.MAX_VALUE);
        }
        titleField.setPromptText("What needs to be done?");
        titleField.setFont(UiKit.bold(14));
        notesArea.setPromptText("Notes (optional)");
        notesArea.setPrefRowCount(3);
        notesArea.setWrapText(true);
        datePicker.setMaxWidth(Double.MAX_VALUE);
        datePicker.setPromptText("No due date");
        timeField.setPromptText("HH:mm  e.g. 18:30 or 6pm");
        tagsField.setPromptText("tags separated by commas");

        HBox priorityRow = new HBox(6);
        for (taskflow.model.Priority p : taskflow.model.Priority.values()) {
            ToggleButton tb = new ToggleButton(p.getLabel());
            tb.setUserData(p);
            tb.setToggleGroup(priorityGroup);
            tb.setFont(UiKit.bold(11));
            HBox.setHgrow(tb, Priority.ALWAYS);
            tb.setMaxWidth(Double.MAX_VALUE);
            Color c = UiKit.color(p.getHex());
            tb.selectedProperty().addListener((obs, was, is) -> {
                tb.setTextFill(is ? Color.WHITE : c);
                tb.setBackground(UiKit.fill(is ? c : UiKit.alpha(c, 0.12), 7));
            });
            tb.setTextFill(c);
            tb.setBackground(UiKit.fill(UiKit.alpha(c, 0.12), 7));
            priorityRow.getChildren().add(tb);
        }
        // a ToggleGroup lets the user deselect everything; prevent that
        priorityGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });

        // ---------------- sub-tasks
        tree.setShowRoot(false);
        tree.setPrefHeight(170);
        tree.setMinHeight(120);
        tree.setCellFactory(tv -> new SubTaskCell());
        subField.setPromptText("Add sub-task (select a node to nest under it)");
        subField.setOnAction(e -> addSubTask());
        Button addSub = UiKit.ghost("Add");
        addSub.setOnAction(e -> addSubTask());
        Button delSub = UiKit.ghost("Remove");
        delSub.setOnAction(e -> removeSubTask());
        subProgress.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(subField, Priority.ALWAYS);
        subBox = new VBox(6, UiKit.label("Checklist", 13, true, UiKit.TEXT), subProgress, subLabel, tree,
                new HBox(6, subField, addSub, delSub));

        // ---------------- buttons
        saveBtn.setOnAction(e -> save());
        doneBtn.setOnAction(e -> toggleComplete());
        focusBtn.setOnAction(e -> {
            if (current != null) {
                ctx.startFocus(current);
            }
        });
        deleteBtn.setOnAction(e -> delete());
        javafx.scene.layout.FlowPane buttons = new javafx.scene.layout.FlowPane(8, 6, saveBtn, doneBtn, focusBtn, deleteBtn);
        buttons.setAlignment(Pos.CENTER_LEFT);

        VBox form = new VBox(8,
                modeLabel, infoLabel,
                field("Title", titleField),
                field("Notes", notesArea),
                field("Priority", priorityRow),
                new HBox(8, grow(field("Category", categoryBox)), grow(field("Status", statusBox))),
                new HBox(8, grow(field("Due date", datePicker)), grow(field("Time", timeField))),
                field("Repeat", recurrenceBox),
                field("Tags", tagsField),
                errorLabel,
                buttons,
                subBox);
        VBox card = UiKit.card(8);
        card.getChildren().setAll(form);
        VBox wrapper = new VBox(card);
        wrapper.setPadding(new Insets(14, 14, 14, 6));
        setContent(wrapper);
        setPrefWidth(400);
        setMinWidth(340);

        showNew(null);
    }

    private static VBox field(String name, javafx.scene.Node control) {
        VBox box = new VBox(3, UiKit.label(name, 11, true, UiKit.MUTED), control);
        return box;
    }

    private static <T extends javafx.scene.Node> T grow(T node) {
        HBox.setHgrow(node, Priority.ALWAYS);
        return node;
    }

    // ------------------------------------------------------------------ public API

    /** Shows an empty form. {@code date} pre-fills the due date (used by the calendar). */
    public void showNew(LocalDate date) {
        current = null;
        modeLabel.setText("New task");
        infoLabel.setText("Fill the form and press Save, or use the quick-add bar.");
        titleField.clear();
        notesArea.clear();
        categoryBox.setValue(Category.OTHER);
        selectPriority(taskflow.model.Priority.MEDIUM);
        statusBox.setValue(Status.PENDING);
        datePicker.setValue(date);
        timeField.clear();
        recurrenceBox.setValue(Recurrence.NONE);
        tagsField.clear();
        errorLabel.setText("");
        clearHighlights();
        subBox.setDisable(true);
        subLabel.setText("Save the task first, then add sub-tasks.");
        subProgress.setProgress(0);
        tree.setRoot(new TreeItem<>(new SubTask("root")));
        saveBtn.setText("Add task");
        doneBtn.setDisable(true);
        focusBtn.setDisable(true);
        deleteBtn.setDisable(true);
    }

    public void show(Task task) {
        if (task == null) {
            showNew(null);
            return;
        }
        current = task;
        modeLabel.setText("Edit task");
        infoLabel.setText("Created " + task.getCreatedAt().toLocalDate().format(DateUtil.FULL)
                + (task.getFocusMinutes() > 0 ? "   |   " + task.getFocusMinutes() + " min of focus time" : "")
                + (task.getCompletedAt() != null ? "   |   Done " + task.getCompletedAt().toLocalDate().format(DateUtil.SHORT) : ""));
        titleField.setText(task.getTitle());
        notesArea.setText(task.getNotes());
        categoryBox.setValue(task.getCategory());
        selectPriority(task.getPriority());
        statusBox.setValue(task.getStatus());
        datePicker.setValue(task.getDueDate());
        timeField.setText(task.getDueTime() == null ? "" : task.getDueTime().format(DateUtil.TIME));
        recurrenceBox.setValue(task.getRecurrence());
        tagsField.setText(String.join(", ", task.getTags()));
        errorLabel.setText("");
        clearHighlights();
        subBox.setDisable(false);
        rebuildTree(task);
        saveBtn.setText("Save changes");
        doneBtn.setText(task.isCompleted() ? "Reopen" : "Mark complete");
        doneBtn.setDisable(false);
        focusBtn.setDisable(task.isCompleted());
        deleteBtn.setDisable(false);
    }

    public Task getCurrent() { return current; }

    public void focusTitle() {
        titleField.requestFocus();
    }

    @Override
    public void refresh() {
        if (current == null) {
            return;
        }
        try {
            Task latest = ctx.manager().findById(current.getId());
            if (latest != current) {                // a new object means the data really changed
                show(latest);
            }
        } catch (taskflow.exception.TaskNotFoundException e) {   // unchecked exception
            showNew(null);
        }
    }

    // ------------------------------------------------------------------ saving

    private void save() {
        errorLabel.setText("");
        clearHighlights();
        try {
            Task t = readForm();
            boolean markDone = statusBox.getValue() == Status.COMPLETED && (current == null || !current.isCompleted());
            if (markDone) {
                t.setStatus(current == null ? Status.PENDING : current.getStatus());
                t.setCompletedAt(null);
            }
            if (current == null) {
                ctx.manager().add(t);
                if (markDone) {
                    ctx.manager().complete(t);
                }
                ctx.toast("Task added", Notification.Level.INFO);
                show(ctx.manager().findById(t.getId()));
            } else {
                ctx.manager().update(t, "Edit \"" + t.getTitle() + "\"");
                if (markDone) {
                    ctx.manager().complete(t);
                }
                ctx.toast("Changes saved", Notification.Level.INFO);
            }
        } catch (InvalidTaskException e) {
            errorLabel.setText(e.getMessage());
            highlight(e.getField());
        } catch (TaskException e) {
            errorLabel.setText(e.getMessage());
        }
    }

    /** Reads every control and builds a Task. Throws InvalidTaskException for bad input. */
    private Task readForm() throws InvalidTaskException {
        String title = titleField.getText() == null ? "" : titleField.getText().trim();
        LocalTime time = null;
        String timeText = timeField.getText() == null ? "" : timeField.getText().trim();
        if (!timeText.isEmpty()) {
            try {
                time = DateUtil.parseTime(timeText);
            } catch (DateTimeParseException | NumberFormatException e) {      // multi-catch
                throw new InvalidTaskException("time", "Time must look like 18:30 or 6:30pm.");
            }
        }
        LocalDate date = null;
        try {
            date = datePicker.getValue();
        } catch (RuntimeException e) {
            throw new InvalidTaskException("due", "That date is not valid.");
        }
        taskflow.model.Priority priority = priorityGroup.getSelectedToggle() == null
                ? taskflow.model.Priority.MEDIUM
                : (taskflow.model.Priority) priorityGroup.getSelectedToggle().getUserData();
        Task t = Task.restore(current == null ? 0 : current.getId(), title, notesArea.getText(),
                categoryBox.getValue(), priority, statusBox.getValue(), date, time, recurrenceBox.getValue(),
                current == null ? LocalDateTime.now() : current.getCreatedAt());
        String tagText = tagsField.getText() == null ? "" : tagsField.getText();
        for (String raw : tagText.split("[,\\s]+")) {
            String tag = raw.replace("#", "").trim().toLowerCase();
            if (!tag.isEmpty() && !t.getTags().contains(tag)) {
                t.getTags().add(tag);
            }
        }
        if (current != null) {
            t.setCompletedAt(current.getCompletedAt());
            t.setFocusMinutes(current.getFocusMinutes());
            for (SubTask s : current.getSubTasks()) {
                t.getSubTasks().add(s.copy());
            }
            if (t.getStatus() == Status.COMPLETED && t.getCompletedAt() == null) {
                t.setCompletedAt(LocalDateTime.now());
            }
        }
        return t;
    }

    private void toggleComplete() {
        if (current == null) {
            return;
        }
        try {
            if (current.isCompleted()) {
                ctx.manager().reopen(current);
            } else {
                ctx.manager().complete(current);
            }
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    private void delete() {
        if (current == null) {
            return;
        }
        if (Dialogs.confirm("Delete", "Delete \"" + current.getTitle() + "\"?\n(Edit > Undo brings it back.)")) {
            try {
                ctx.manager().delete(List.of(current));
                showNew(null);
            } catch (TaskException e) {
                ctx.showError(e);
            }
        }
    }

    private void selectPriority(taskflow.model.Priority p) {
        for (javafx.scene.control.Toggle tg : priorityGroup.getToggles()) {
            if (tg.getUserData() == p) {
                tg.setSelected(true);
            }
        }
    }

    private void highlight(String field) {
        javafx.scene.Node node = null;
        switch (field == null ? "" : field) {
            case "title": node = titleField; break;
            case "time": node = timeField; break;
            case "tags": node = tagsField; break;
            case "due": node = datePicker; break;
            default: break;
        }
        if (node instanceof javafx.scene.layout.Region) {
            ((javafx.scene.layout.Region) node).setBorder(UiKit.outline(UiKit.DANGER, 4, 1.5));
            node.requestFocus();
        }
    }

    private void clearHighlights() {
        for (javafx.scene.layout.Region r : List.of(titleField, timeField, tagsField, datePicker)) {
            r.setBorder(null);
        }
    }

    // ------------------------------------------------------------------ sub-task tree

    private void rebuildTree(Task task) {
        TreeItem<SubTask> root = new TreeItem<>(new SubTask(task.getTitle()));
        root.setExpanded(true);
        for (SubTask s : task.getSubTasks()) {
            root.getChildren().add(buildItem(s));
        }
        tree.setRoot(root);
        int percent = task.subTaskPercent();
        subProgress.setProgress(task.totalSubTasks() == 0 ? 0 : percent / 100.0);
        subLabel.setText(task.totalSubTasks() == 0 ? "No sub-tasks yet."
                : task.doneSubTasks() + " of " + task.totalSubTasks() + " done (" + percent + "%)");
    }

    /** Recursion: converts a SubTask and all its children into TreeItems. */
    private TreeItem<SubTask> buildItem(SubTask s) {
        TreeItem<SubTask> item = new TreeItem<>(s);
        item.setExpanded(true);
        for (SubTask child : s.getChildren()) {
            item.getChildren().add(buildItem(child));
        }
        return item;
    }

    /** Position of an item as a list of child indexes from the root, e.g. [1, 0] = 2nd node, its 1st child. */
    private List<Integer> pathOf(TreeItem<SubTask> item) {
        List<Integer> path = new ArrayList<>();
        TreeItem<SubTask> node = item;
        while (node != null && node.getParent() != null) {
            path.add(0, node.getParent().getChildren().indexOf(node));
            node = node.getParent();
        }
        return path;
    }

    private SubTask resolve(Task task, List<Integer> path) {
        SubTask node = null;
        List<SubTask> level = task.getSubTasks();
        for (int index : path) {
            node = level.get(index);
            level = node.getChildren();
        }
        return node;
    }

    private void editSubTasks(String label, java.util.function.Consumer<Task> change) {
        if (current == null) {
            return;
        }
        Task copy = current.copy();
        change.accept(copy);
        try {
            ctx.manager().update(copy, label + " on \"" + copy.getTitle() + "\"");
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    private void addSubTask() {
        String text = subField.getText() == null ? "" : subField.getText().trim();
        if (text.isEmpty() || current == null) {
            return;
        }
        TreeItem<SubTask> selected = tree.getSelectionModel().getSelectedItem();
        List<Integer> path = selected == null ? new ArrayList<>() : pathOf(selected);
        subField.clear();
        editSubTasks("Add sub-task", copy -> {
            SubTask parent = resolve(copy, path);
            if (parent == null) {
                copy.getSubTasks().add(new SubTask(text));
            } else {
                parent.addChild(new SubTask(text));
            }
        });
    }

    private void removeSubTask() {
        TreeItem<SubTask> selected = tree.getSelectionModel().getSelectedItem();
        if (selected == null || selected.getParent() == null) {
            return;
        }
        List<Integer> path = pathOf(selected);
        editSubTasks("Remove sub-task", copy -> copy.removeSubTask(resolve(copy, path)));
    }

    /** Tree row with a check box. */
    private class SubTaskCell extends TreeCell<SubTask> {
        @Override
        protected void updateItem(SubTask s, boolean empty) {
            super.updateItem(s, empty);
            if (empty || s == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            CheckBox box = new CheckBox(s.getText());
            box.setSelected(s.isDone());
            box.setFont(UiKit.font(13));
            box.setOnAction(e -> {
                List<Integer> path = pathOf(getTreeItem());
                boolean value = box.isSelected();
                editSubTasks("Tick sub-task", copy -> resolve(copy, path).setDone(value));
            });
            setText(null);
            setGraphic(box);
        }
    }
}

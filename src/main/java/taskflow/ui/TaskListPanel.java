package taskflow.ui;

import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.exception.InvalidTaskException;
import taskflow.exception.TaskException;
import taskflow.model.Status;
import taskflow.model.Task;
import taskflow.service.QuickAddParser;
import taskflow.service.SortMode;
import taskflow.service.TaskFilter;
import taskflow.thread.Notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The main task list: quick-add bar with live preview, search, filters, sorting, bulk actions
 * and a context menu. Almost every control here has an event handler.
 */
public class TaskListPanel extends BorderPane implements Refreshable {

    private final AppContext ctx;
    private final TaskFilter filter;
    private final ListView<Task> list = new ListView<>();
    private final TextField quickField = new TextField();
    private final Label preview = UiKit.muted("");
    private final TextField searchField = new TextField();
    private final ComboBox<String> priorityBox = new ComboBox<>();
    private final ComboBox<SortMode> sortBox = new ComboBox<>();
    private final CheckBox hideDone = new CheckBox("Hide completed");
    private final Label countLabel = UiKit.muted("");
    private final Label emptyLabel = UiKit.label("Nothing here yet - type a task above and press Enter.", 14, false, UiKit.MUTED);
    private Consumer<Task> onSelect = t -> { };
    private boolean refreshing = false;

    public TaskListPanel(AppContext ctx, TaskFilter filter, Runnable onFilterChanged) {
        this.ctx = ctx;
        this.filter = filter;
        setPadding(new Insets(14));
        setBackground(UiKit.fill(UiKit.PAGE, 0));

        setTop(buildTop(onFilterChanged));
        buildList();
        BorderPane.setMargin(list, new Insets(10, 0, 6, 0));
        setCenter(list);
        setBottom(countLabel);
    }

    public ListView<Task> getList() { return list; }

    public TextField getSearchField() { return searchField; }

    public TextField getQuickField() { return quickField; }

    public void setOnSelect(Consumer<Task> onSelect) { this.onSelect = onSelect; }

    // ------------------------------------------------------------------ building

    private VBox buildTop(Runnable onFilterChanged) {
        quickField.setPromptText("Quick add:  Submit AAT report friday 5pm !high #study @java");
        quickField.setFont(UiKit.font(14));
        quickField.setPrefHeight(38);
        HBox.setHgrow(quickField, Priority.ALWAYS);
        Button add = UiKit.button("Add");
        add.setPrefHeight(38);
        Button help = UiKit.ghost("?");
        help.setPrefHeight(38);
        help.setTooltip(new Tooltip("Words understood by quick add:\n"
                + "today, tomorrow, next week, monday..sunday, in 3 days, 15/12\n"
                + "6pm, 18:30     !low !medium !high !critical\n"
                + "#study #work #health ...     @tag     daily weekly monthly"));

        quickField.setOnAction(e -> quickAdd());                       // Enter key
        add.setOnAction(e -> quickAdd());
        help.setOnAction(e -> Dialogs.text("Quick add syntax", helpText()));
        quickField.textProperty().addListener((obs, old, text) -> updatePreview(text));

        HBox quick = new HBox(8, quickField, add, help);
        quick.setAlignment(Pos.CENTER);

        searchField.setPromptText("Search title, notes, tags...");
        searchField.setPrefWidth(190);
        priorityBox.setPrefWidth(135);
        sortBox.setPrefWidth(160);
        hideDone.setText("Hide done");
        searchField.textProperty().addListener((obs, old, text) -> {   // property listener
            filter.setSearch(text);
            onFilterChanged.run();
        });

        priorityBox.getItems().add("All priorities");
        for (taskflow.model.Priority p : taskflow.model.Priority.values()) {
            priorityBox.getItems().add(p.getLabel());
        }
        priorityBox.getSelectionModel().selectFirst();
        priorityBox.setOnAction(e -> {
            int idx = priorityBox.getSelectionModel().getSelectedIndex();
            filter.setPriority(idx <= 0 ? null : taskflow.model.Priority.values()[idx - 1]);
            onFilterChanged.run();
        });

        sortBox.getItems().addAll(SortMode.values());
        sortBox.getSelectionModel().selectFirst();
        sortBox.setOnAction(e -> refresh());

        hideDone.setOnAction(e -> {
            filter.setHideCompleted(hideDone.isSelected());
            onFilterChanged.run();
        });

        Button doneBtn = UiKit.ghost("Complete");
        doneBtn.setOnAction(e -> completeSelected());
        Button delBtn = UiKit.button("Delete", UiKit.DANGER);
        delBtn.setOnAction(e -> deleteSelected());

        javafx.scene.layout.FlowPane tools = new javafx.scene.layout.FlowPane(8, 6,
                searchField, priorityBox, sortBox, hideDone, doneBtn, delBtn);
        tools.setAlignment(Pos.CENTER_LEFT);
        tools.setColumnHalignment(javafx.geometry.HPos.LEFT);

        preview.setPadding(new Insets(0, 0, 0, 4));
        VBox top = new VBox(8, quick, preview, tools);
        return top;
    }

    private void buildList() {
        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        list.setFixedCellSize(-1);
        list.setCellFactory(lv -> new TaskCell(this::toggle));
        list.setPlaceholder(emptyLabel);
        list.setBackground(UiKit.fill(Color.WHITE, 12));
        list.setBorder(UiKit.outline(UiKit.LINE, 12, 1));

        list.getSelectionModel().getSelectedItems().addListener(
                (javafx.collections.ListChangeListener<Task>) change -> {
                    if (refreshing) {
                        return;
                    }
                    ObservableList<Task> sel = list.getSelectionModel().getSelectedItems();
                    onSelect.accept(sel.size() == 1 ? sel.get(0) : null);
                });

        list.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                Task t = list.getSelectionModel().getSelectedItem();
                if (t != null) {
                    ctx.openTask(t);
                }
            }
        });
        list.setOnKeyPressed(e -> {                                    // keyboard events
            if (e.getCode() == KeyCode.DELETE) {
                deleteSelected();
            } else if (e.getCode() == KeyCode.SPACE) {
                Task t = list.getSelectionModel().getSelectedItem();
                if (t != null) {
                    toggle(t);
                }
                e.consume();
            }
        });
        list.setContextMenu(buildContextMenu());
    }

    private ContextMenu buildContextMenu() {
        MenuItem toggle = new MenuItem("Complete / reopen");
        toggle.setOnAction(e -> {
            for (Task t : selection()) {
                toggle(t);
            }
        });
        MenuItem focus = new MenuItem("Start focus session");
        focus.setOnAction(e -> {
            Task t = list.getSelectionModel().getSelectedItem();
            if (t != null) {
                ctx.startFocus(t);
            }
        });
        Menu priority = new Menu("Set priority");
        for (taskflow.model.Priority p : taskflow.model.Priority.values()) {
            MenuItem mi = new MenuItem(p.getLabel());
            mi.setOnAction(e -> changeSelected("Priority " + p, c -> c.setPriority(p)));
            priority.getItems().add(mi);
        }
        Menu status = new Menu("Move to");
        for (Status s : Status.values()) {
            MenuItem mi = new MenuItem(s.getLabel());
            mi.setOnAction(e -> {
                for (Task t : selection()) {
                    try {
                        ctx.manager().setStatus(t, s);
                    } catch (TaskException ex) {
                        ctx.showError(ex);
                    }
                }
            });
            status.getItems().add(mi);
        }
        MenuItem dup = new MenuItem("Duplicate");
        dup.setOnAction(e -> duplicate());
        MenuItem del = new MenuItem("Delete");
        del.setOnAction(e -> deleteSelected());
        return new ContextMenu(toggle, focus, new SeparatorMenuItem(), priority, status, dup,
                new SeparatorMenuItem(), del);
    }

    // ------------------------------------------------------------------ actions

    private List<Task> selection() {
        return new ArrayList<>(list.getSelectionModel().getSelectedItems());
    }

    private void quickAdd() {
        String text = quickField.getText();
        try {
            Task t = QuickAddParser.parse(text);
            ctx.manager().add(t);
            quickField.clear();
            ctx.toast("Added \"" + t.getTitle() + "\"", Notification.Level.INFO);
            selectById(t.getId());
        } catch (InvalidTaskException e) {                  // specific exception first
            ctx.toast(e.getMessage(), Notification.Level.WARNING);
        } catch (TaskException e) {                         // then the general one
            ctx.showError(e);
        }
    }

    private void updatePreview(String text) {
        if (text == null || text.trim().isEmpty()) {
            preview.setText("Tip: dates, times, !priority, #category, @tags and 'daily' are understood automatically.");
            return;
        }
        try {
            preview.setText(QuickAddParser.preview(QuickAddParser.parse(text)));
            preview.setTextFill(UiKit.theme().getPrimary());
        } catch (InvalidTaskException e) {
            preview.setText(e.getMessage());
            preview.setTextFill(UiKit.MUTED);
        }
    }

    void toggle(Task t) {
        try {
            if (t.isCompleted()) {
                ctx.manager().reopen(t);
            } else {
                Optional<Task> next = ctx.manager().complete(t);
                if (next.isPresent()) {
                    ctx.toast("Done! Next \"" + t.getTitle() + "\" is scheduled for "
                            + taskflow.util.DateUtil.friendly(next.get().getDueDate()), Notification.Level.INFO);
                }
            }
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    public void completeSelected() {
        try {
            int n = ctx.manager().completeAll(selection());
            if (n > 0) {
                ctx.toast(n + " task(s) completed");
            }
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    public void deleteSelected() {
        List<Task> victims = selection();
        if (victims.isEmpty()) {
            return;
        }
        String what = victims.size() == 1 ? "\"" + victims.get(0).getTitle() + "\"" : victims.size() + " tasks";
        if (!Dialogs.confirm("Delete", "Delete " + what + "?\n(You can bring it back with Edit > Undo.)")) {
            return;
        }
        try {
            ctx.manager().delete(victims);
            ctx.toast("Deleted " + what + " - press Ctrl+Z to undo");
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    private void changeSelected(String label, Consumer<Task> change) {
        for (Task t : selection()) {
            Task copy = t.copy();
            change.accept(copy);
            try {
                ctx.manager().update(copy, label + " for \"" + t.getTitle() + "\"");
            } catch (TaskException e) {
                ctx.showError(e);
            }
        }
    }

    private void duplicate() {
        Task t = list.getSelectionModel().getSelectedItem();
        if (t == null) {
            return;
        }
        Task copy = t.copy();
        copy.setId(0);
        copy.setTitle(t.getTitle() + " (copy)");
        copy.reopen();
        copy.getSubTasks().clear();
        try {
            ctx.manager().add(copy);
        } catch (TaskException e) {
            ctx.showError(e);
        }
    }

    public void selectById(int id) {
        for (Task t : list.getItems()) {
            if (t.getId() == id) {
                list.getSelectionModel().clearSelection();
                list.getSelectionModel().select(t);
                list.scrollTo(t);
                return;
            }
        }
    }

    private String helpText() {
        return "Type a sentence and press Enter - TaskFlow works out the details.\n\n"
                + "DATES   today, tomorrow, next week, monday ... sunday, in 3 days, in 2 weeks, 15/12\n"
                + "TIME    6pm, 6:30pm, 18:30\n"
                + "PRIORITY  !low  !medium  !high  !critical\n"
                + "CATEGORY  #work #study #personal #health #finance #shopping #other\n"
                + "TAGS    @java @exam\n"
                + "REPEAT  daily, weekly, monthly\n\n"
                + "Example:\n   Submit DBMS record friday 5pm !high #study @lab\n\n"
                + "Everything that is not a keyword becomes the title.";
    }

    // ------------------------------------------------------------------ Refreshable

    @Override
    public void refresh() {
        refreshing = true;
        List<Integer> keep = new ArrayList<>();
        for (Task t : list.getSelectionModel().getSelectedItems()) {
            keep.add(t.getId());                                   // autoboxing int -> Integer
        }
        var items = ctx.manager().getTasks(filter, sortBox.getValue() == null ? SortMode.SMART : sortBox.getValue());
        list.getItems().setAll(items);
        list.getSelectionModel().clearSelection();
        for (int i = 0; i < items.size(); i++) {
            if (keep.contains(items.get(i).getId())) {
                list.getSelectionModel().select(i);
            }
        }
        int open = 0;
        for (Task t : items) {
            if (!t.isCompleted()) {
                open++;
            }
        }
        countLabel.setText(items.size() + " task(s) shown, " + open + " open   |   Double-click to edit, Space to complete, Delete to remove");
        countLabel.setPadding(new Insets(2, 0, 0, 4));
        refreshing = false;
        updatePreview(quickField.getText());
    }
}

package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.exception.TaskException;
import taskflow.exception.TaskNotFoundException;
import taskflow.model.Status;
import taskflow.model.Task;
import taskflow.service.SmartList;
import taskflow.service.SortMode;
import taskflow.service.TaskFilter;
import taskflow.thread.Notification;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static taskflow.util.DateUtil.friendly;

/**
 * Kanban board with three columns. Cards are moved between columns with DRAG AND DROP:
 * setOnDragDetected, setOnDragOver, setOnDragDropped are the event handlers involved.
 */
public class BoardPanel extends VBox implements Refreshable {

    private static final int DONE_LIMIT = 12;

    private final AppContext ctx;
    private final TaskFilter shared;
    private final Map<Status, VBox> columns = new EnumMap<>(Status.class);
    private final Map<Status, VBox> cardBoxes = new EnumMap<>(Status.class);
    private final Map<Status, Label> headers = new EnumMap<>(Status.class);

    public BoardPanel(AppContext ctx, TaskFilter shared) {
        this.ctx = ctx;
        this.shared = shared;
        setPadding(new Insets(14));
        setSpacing(10);
        setBackground(UiKit.fill(UiKit.PAGE, 0));

        Label hint = UiKit.muted("Drag a card to another column to change its status. Double-click a card to edit it.");
        HBox board = new HBox(14);
        VBox.setVgrow(board, Priority.ALWAYS);
        for (Status s : Status.values()) {
            VBox col = buildColumn(s);
            HBox.setHgrow(col, Priority.ALWAYS);
            board.getChildren().add(col);
        }
        getChildren().addAll(UiKit.heading("Board"), hint, board);
    }

    private VBox buildColumn(Status status) {
        Color accent = status == Status.COMPLETED ? UiKit.SUCCESS
                : status == Status.IN_PROGRESS ? UiKit.theme().getPrimary() : Color.web("#78909C");
        Label header = UiKit.label(status.getLabel(), 14, true, accent);
        headers.put(status, header);

        VBox cards = new VBox(8);
        cards.setPadding(new Insets(4, 2, 4, 2));
        cardBoxes.put(status, cards);
        ScrollPane scroll = new ScrollPane(cards);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setBackground(null);
        scroll.setBorder(null);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox col = new VBox(8, header, scroll);
        col.setPadding(new Insets(12));
        col.setMinWidth(240);
        col.setBackground(UiKit.fill(UiKit.alpha(accent, 0.07), 12));
        col.setBorder(UiKit.outline(UiKit.alpha(accent, 0.25), 12, 1));
        columns.put(status, col);

        // ---- drop target events
        col.setOnDragOver(e -> {
            if (e.getGestureSource() != col && e.getDragboard().hasString()) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
            e.consume();
        });
        col.setOnDragEntered(e -> col.setBackground(UiKit.fill(UiKit.alpha(accent, 0.20), 12)));
        col.setOnDragExited(e -> col.setBackground(UiKit.fill(UiKit.alpha(accent, 0.07), 12)));
        col.setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            boolean ok = false;
            if (db.hasString()) {
                try {
                    Task t = ctx.manager().findById(Integer.parseInt(db.getString()));
                    ctx.manager().setStatus(t, status);
                    ctx.toast("Moved \"" + t.getTitle() + "\" to " + status.getLabel(), Notification.Level.INFO);
                    ok = true;
                } catch (NumberFormatException | TaskNotFoundException ex) {
                    ctx.toast("That card no longer exists", Notification.Level.WARNING);
                } catch (TaskException ex) {
                    ctx.showError(ex);
                }
            }
            e.setDropCompleted(ok);
            e.consume();
        });
        return col;
    }

    private VBox buildCard(Task t) {
        Color stripe = UiKit.color(t.getPriority().getHex());
        Label title = UiKit.label(t.getTitle(), 13, true, t.isCompleted() ? UiKit.MUTED : UiKit.TEXT);
        title.setWrapText(true);
        HBox chips = new HBox(5, UiKit.chip(t.getCategory().getLabel(), UiKit.color(t.getCategory().getHex())),
                UiKit.chip(t.getPriority().getLabel(), stripe));
        VBox card = new VBox(6, title, chips);
        if (t.getDueDate() != null) {
            Label due = UiKit.label(friendly(t.getDueDate()) + (t.getDueTime() == null ? "" : "  " + t.getDueTime()),
                    11, t.isOverdue(), t.isOverdue() ? UiKit.DANGER : UiKit.MUTED);
            card.getChildren().add(due);
        }
        if (t.totalSubTasks() > 0) {
            card.getChildren().add(UiKit.label("\u2713 " + t.doneSubTasks() + "/" + t.totalSubTasks() + " sub-tasks", 11, false, UiKit.MUTED));
        }
        card.setPadding(new Insets(9, 10, 9, 12));
        card.setBackground(UiKit.fill(Color.WHITE, 9));
        card.setBorder(UiKit.outline(UiKit.LINE, 9, 1));
        card.setCursor(javafx.scene.Cursor.OPEN_HAND);

        // ---- drag source events
        card.setOnDragDetected(e -> {
            Dragboard db = card.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.putString(String.valueOf(t.getId()));
            db.setContent(content);
            db.setDragView(card.snapshot(null, null));
            e.consume();
        });
        card.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                ctx.openTask(t);
            }
        });
        card.setOnMouseEntered(e -> card.setBorder(UiKit.outline(stripe, 9, 1.5)));
        card.setOnMouseExited(e -> card.setBorder(UiKit.outline(UiKit.LINE, 9, 1)));
        return card;
    }

    @Override
    public void refresh() {
        TaskFilter f = new TaskFilter();          // board ignores the smart list but keeps search / category / priority
        f.setCategory(shared.getCategory());
        f.setPriority(shared.getPriority());
        f.setSearch(shared.getSearch());
        f.setSmartList(SmartList.ALL);
        List<Task> all = ctx.manager().getTasks(f, SortMode.SMART);

        for (Status s : Status.values()) {
            VBox box = cardBoxes.get(s);
            box.getChildren().clear();
            int count = 0;
            for (Task t : all) {
                if (t.getStatus() != s) {
                    continue;
                }
                count++;
                if (s == Status.COMPLETED && count > DONE_LIMIT) {
                    continue;
                }
                box.getChildren().add(buildCard(t));
            }
            headers.get(s).setText(s.getLabel() + "  (" + count + ")");
            if (count == 0) {
                Label empty = UiKit.muted("Drop tasks here");
                empty.setAlignment(Pos.CENTER);
                empty.setPadding(new Insets(20, 0, 0, 8));
                box.getChildren().add(empty);
            }
        }
    }
}

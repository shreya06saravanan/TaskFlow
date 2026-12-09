package taskflow.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.model.Category;
import taskflow.model.Task;
import taskflow.service.SmartList;
import taskflow.service.TaskFilter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Left navigation: smart lists (Today, Overdue ...) and categories, each with a live counter.
 * Clicking an entry changes the shared TaskFilter - an example of event handling.
 */
public class SidebarPanel extends VBox implements Refreshable {

    /** One clickable row: coloured dot + name + counter badge. */
    private static class NavItem extends HBox {
        private final Label name;
        private final Label count;
        private final Color accent;
        private boolean selected;

        NavItem(String text, Color accent) {
            this.accent = accent;
            this.name = UiKit.label(text, 13, false, UiKit.TEXT);
            this.count = UiKit.label("0", 11, true, UiKit.MUTED);
            Label dot = UiKit.label("\u25CF", 11, false, accent);
            setAlignment(Pos.CENTER_LEFT);
            setSpacing(8);
            setPadding(new Insets(7, 10, 7, 10));
            setCursor(Cursor.HAND);
            getChildren().addAll(dot, name, UiKit.spacer(), count);
            setOnMouseEntered(e -> { if (!selected) setBackground(UiKit.fill(UiKit.alpha(accent, 0.08), 8)); });
            setOnMouseExited(e -> { if (!selected) setBackground(null); });
        }

        void setSelected(boolean value) {
            selected = value;
            setBackground(value ? UiKit.fill(UiKit.alpha(accent, 0.16), 8) : null);
            name.setFont(value ? UiKit.bold(13) : UiKit.font(13));
        }

        void setCount(int n) {
            count.setText(String.valueOf(n));
        }
    }

    private final AppContext ctx;
    private final TaskFilter filter;
    private final Runnable onFilterChanged;
    private final Map<SmartList, NavItem> smartItems = new EnumMap<>(SmartList.class);
    private final Map<Category, NavItem> categoryItems = new EnumMap<>(Category.class);
    private final List<NavItem> all = new ArrayList<>();

    public SidebarPanel(AppContext ctx, TaskFilter filter, Runnable onFilterChanged) {
        this.ctx = ctx;
        this.filter = filter;
        this.onFilterChanged = onFilterChanged;
        setPadding(new Insets(14, 12, 14, 12));
        setSpacing(3);
        setPrefWidth(220);
        setMinWidth(200);
        setBackground(UiKit.fill(Color.WHITE, 0));
        setBorder(UiKit.leftStripe(Color.TRANSPARENT, 0));

        Label smartTitle = UiKit.label("SMART LISTS", 11, true, UiKit.MUTED);
        smartTitle.setPadding(new Insets(0, 0, 4, 10));
        getChildren().add(smartTitle);
        for (SmartList s : SmartList.values()) {          // values() of an enum
            NavItem item = new NavItem(s.getLabel(), accentFor(s));
            item.setOnMouseClicked(e -> chooseSmart(s));
            smartItems.put(s, item);
            all.add(item);
            getChildren().add(item);
        }

        Label catTitle = UiKit.label("CATEGORIES", 11, true, UiKit.MUTED);
        catTitle.setPadding(new Insets(14, 0, 4, 10));
        getChildren().add(catTitle);
        for (Category c : Category.values()) {
            NavItem item = new NavItem(c.getLabel(), UiKit.color(c.getHex()));
            item.setOnMouseClicked(e -> chooseCategory(c));
            categoryItems.put(c, item);
            all.add(item);
            getChildren().add(item);
        }
        highlight();
        refresh();
    }

    private Color accentFor(SmartList s) {
        switch (s) {
            case OVERDUE:
                return UiKit.DANGER;
            case TODAY:
                return Color.web("#FB8C00");
            case COMPLETED:
                return UiKit.SUCCESS;
            default:
                return UiKit.theme().getPrimary();
        }
    }

    private void chooseSmart(SmartList s) {
        filter.setSmartList(s);
        filter.setCategory(null);
        highlight();
        onFilterChanged.run();
    }

    private void chooseCategory(Category c) {
        // clicking the active category again switches the category filter off
        filter.setCategory(filter.getCategory() == c ? null : c);
        filter.setSmartList(SmartList.ALL);
        highlight();
        onFilterChanged.run();
    }

    private void highlight() {
        for (NavItem n : all) {
            n.setSelected(false);
        }
        if (filter.getCategory() != null) {
            categoryItems.get(filter.getCategory()).setSelected(true);
        } else {
            smartItems.get(filter.getSmartList()).setSelected(true);
        }
    }

    @Override
    public void refresh() {
        Map<SmartList, Integer> smartCounts = new EnumMap<>(SmartList.class);
        Map<Category, Integer> catCounts = new EnumMap<>(Category.class);
        LocalDate today = LocalDate.now();
        for (var t : ctx.manager().getAll()) {
            for (SmartList s : SmartList.values()) {
                if (s.matches(t, today)) {
                    smartCounts.merge(s, 1, Integer::sum);
                }
            }
            if (!t.isCompleted()) {
                catCounts.merge(t.getCategory(), 1, Integer::sum);
            }
        }
        for (SmartList s : SmartList.values()) {
            smartItems.get(s).setCount(smartCounts.getOrDefault(s, 0));
        }
        for (Category c : Category.values()) {
            categoryItems.get(c).setCount(catCounts.getOrDefault(c, 0));
        }
    }
}

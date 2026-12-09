package taskflow.ui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import taskflow.model.Category;
import taskflow.service.Stats;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;

/** Dashboard with summary cards and three charts. Numbers come from TaskManager.computeStats(). */
public class StatsPanel extends ScrollPane implements Refreshable {

    private final AppContext ctx;
    private final FlowPane cards = new FlowPane(12, 12);
    private final ProgressBar rate = new ProgressBar(0);
    private final Label rateLabel = UiKit.label("", 13, true, UiKit.TEXT);
    private final PieChart pie = new PieChart();
    private final BarChart<String, Number> priorityChart;
    private final BarChart<String, Number> weekChart;
    private final VBox insights = UiKit.card(6);

    public StatsPanel(AppContext ctx) {
        this.ctx = ctx;
        setFitToWidth(true);
        setBackground(UiKit.fill(UiKit.PAGE, 0));
        setBorder(null);

        rate.setPrefWidth(380);
        rate.setPrefHeight(16);
        HBox rateRow = new HBox(12, UiKit.label("Overall completion", 13, true, UiKit.MUTED), rate, rateLabel);
        rateRow.setAlignment(Pos.CENTER_LEFT);

        pie.setLegendVisible(false);
        pie.setLabelsVisible(true);
        pie.setAnimated(false);
        pie.setPrefSize(380, 300);
        pie.setTitle("Tasks by category");

        CategoryAxis x1 = new CategoryAxis();
        NumberAxis y1 = new NumberAxis();
        y1.setMinorTickVisible(false);
        y1.setTickUnit(1);
        priorityChart = new BarChart<>(x1, y1);
        priorityChart.setTitle("Open tasks by priority");
        priorityChart.setLegendVisible(false);
        priorityChart.setAnimated(false);
        priorityChart.setPrefSize(380, 300);

        CategoryAxis x2 = new CategoryAxis();
        NumberAxis y2 = new NumberAxis();
        y2.setMinorTickVisible(false);
        y2.setTickUnit(1);
        weekChart = new BarChart<>(x2, y2);
        weekChart.setTitle("Tasks completed in the last 7 days");
        weekChart.setLegendVisible(false);
        weekChart.setAnimated(false);
        weekChart.setPrefSize(380, 300);

        HBox charts = new HBox(12, wrap(pie), wrap(priorityChart), wrap(weekChart));
        for (Node n : charts.getChildren()) {
            HBox.setHgrow(n, Priority.ALWAYS);
        }
        VBox content = new VBox(14, UiKit.heading("Insights"), cards, rateRow, charts, insights);
        content.setPadding(new Insets(14));
        setContent(content);
    }

    private static VBox wrap(Node chart) {
        VBox card = UiKit.card(0);
        card.getChildren().add(chart);
        return card;
    }

    private static VBox statCard(String title, String value, Color accent) {
        Label v = UiKit.label(value, 26, true, accent);
        Label t = UiKit.label(title, 12, false, UiKit.MUTED);
        VBox box = new VBox(2, v, t);
        box.setPadding(new Insets(12, 18, 12, 18));
        box.setMinWidth(130);
        box.setBackground(UiKit.fill(Color.WHITE, 12));
        box.setBorder(UiKit.outline(UiKit.LINE, 12, 1));
        return box;
    }

    @Override
    public void refresh() {
        var s = ctx.manager().computeStats();          // local variable type inference (var)
        Color primary = UiKit.theme().getPrimary();

        cards.getChildren().setAll(
                statCard("Total tasks", String.valueOf(s.total), primary),
                statCard("Completed", String.valueOf(s.completed), UiKit.SUCCESS),
                statCard("In progress", String.valueOf(s.inProgress), primary),
                statCard("To do", String.valueOf(s.pending), Color.web("#78909C")),
                statCard("Overdue", String.valueOf(s.overdue), UiKit.DANGER),
                statCard("Due today", String.valueOf(s.dueToday), Color.web("#FB8C00")),
                statCard("Day streak", String.valueOf(s.streakDays), Color.web("#8E24AA")),
                statCard("Focus minutes", String.valueOf(s.focusMinutes), Color.web("#00897B")));

        rate.setProgress(s.completionRate);
        rateLabel.setText(String.format("%.0f%%", s.completionRate * 100));

        // ---- category pie chart
        pie.setData(FXCollections.observableArrayList());
        for (Category c : Category.values()) {
            Integer n = s.byCategory.get(c);
            if (n != null && n > 0) {
                PieChart.Data d = new PieChart.Data(c.getLabel() + " (" + n + ")", n);
                pie.getData().add(d);
                colorNode(d.nodeProperty().get(), UiKit.color(c.getHex()));
                d.nodeProperty().addListener((obs, old, node) -> colorNode(node, UiKit.color(c.getHex())));
            }
        }

        // ---- priority bar chart
        XYChart.Series<String, Number> sp = new XYChart.Series<>();
        for (taskflow.model.Priority p : taskflow.model.Priority.values()) {
            XYChart.Data<String, Number> d = new XYChart.Data<>(p.getLabel(), s.openByPriority.getOrDefault(p, 0));
            sp.getData().add(d);
            colorNode(d.getNode(), UiKit.color(p.getHex()));
            d.nodeProperty().addListener((obs, old, node) -> colorNode(node, UiKit.color(p.getHex())));
        }
        priorityChart.getData().setAll(sp);
        fixAxis(priorityChart, s.openByPriority.values());

        // ---- last 7 days
        XYChart.Series<String, Number> sw = new XYChart.Series<>();
        for (Map.Entry<LocalDate, Integer> e : s.completedPerDay.entrySet()) {
            String name = e.getKey().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            XYChart.Data<String, Number> d = new XYChart.Data<>(name, e.getValue());
            sw.getData().add(d);
            colorNode(d.getNode(), primary);
            d.nodeProperty().addListener((obs, old, node) -> colorNode(node, primary));
        }
        weekChart.getData().setAll(sw);
        fixAxis(weekChart, s.completedPerDay.values());

        buildInsights(s);
    }

    /** Whole-number axis: 0 .. (largest value + 1), one tick per unit. */
    private static void fixAxis(BarChart<String, Number> chart, java.util.Collection<Integer> values) {
        int max = 1;
        for (int v : values) {                       // unboxing
            max = Math.max(max, v);
        }
        NumberAxis axis = (NumberAxis) chart.getYAxis();
        axis.setAutoRanging(false);
        axis.setLowerBound(0);
        axis.setUpperBound(max + 1);
        axis.setTickUnit(max > 10 ? 2 : 1);
    }

    private static void colorNode(Node node, Color c) {
        if (node instanceof javafx.scene.layout.Region) {
            ((javafx.scene.layout.Region) node).setBackground(UiKit.fill(c, 3));
        }
    }

    private void buildInsights(Stats s) {
        insights.getChildren().clear();
        insights.getChildren().add(UiKit.label("What your data says", 14, true, UiKit.TEXT));

        LocalDate bestDay = null;
        int best = 0;
        for (Map.Entry<LocalDate, Integer> e : s.completedPerDay.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                bestDay = e.getKey();
            }
        }
        Category top = null;
        int topCount = 0;
        for (Map.Entry<Category, Integer> e : s.byCategory.entrySet()) {
            if (e.getValue() > topCount) {
                topCount = e.getValue();
                top = e.getKey();
            }
        }
        insights.getChildren().add(UiKit.label(bestDay == null
                ? "\u2022  Complete a task to start building your productivity history."
                : "\u2022  Your most productive day this week was "
                + bestDay.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " with " + best + " completed task(s)."));
        if (top != null) {
            insights.getChildren().add(UiKit.label("\u2022  " + top.getLabel() + " is your busiest category (" + topCount + " tasks)."));
        }
        insights.getChildren().add(UiKit.label(s.overdue == 0
                ? "\u2022  Nothing is overdue - great job staying on schedule!"
                : "\u2022  " + s.overdue + " task(s) are overdue. Open the Overdue smart list to catch up."));
        insights.getChildren().add(UiKit.label(s.streakDays > 1
                ? "\u2022  You are on a " + s.streakDays + "-day completion streak. Keep it going!"
                : "\u2022  Complete at least one task every day to build a streak."));
    }
}

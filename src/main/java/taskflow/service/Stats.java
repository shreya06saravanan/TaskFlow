package taskflow.service;

import taskflow.model.Category;
import taskflow.model.Priority;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Plain data holder with the numbers shown on the dashboard and insight charts. */
public class Stats {
    public int total;
    public int pending;
    public int inProgress;
    public int completed;
    public int overdue;
    public int dueToday;
    public int streakDays;
    public int focusMinutes;
    public double completionRate;                                   // 0.0 - 1.0
    public final Map<Category, Integer> byCategory = new EnumMap<>(Category.class);
    public final Map<Priority, Integer> openByPriority = new EnumMap<>(Priority.class);
    public final Map<LocalDate, Integer> completedPerDay = new LinkedHashMap<>();
}

package taskflow.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A single to-do item.
 *
 * OOP concepts used here:
 *  - inheritance  : extends the abstract class Entry
 *  - interfaces   : implements Completable and Comparable&lt;Task&gt;
 *  - constructors : overloaded constructors chained with this(...)
 *  - overriding   : describe() and urgencyScore() from Entry
 *  - access control: private fields, protected constructor, public API
 */
public class Task extends Entry implements Completable, Comparable<Task> {

    private String notes;
    private Category category;
    private Priority priority;
    private Status status;
    private LocalDate dueDate;          // may be null
    private LocalTime dueTime;          // may be null
    private LocalDateTime completedAt;  // null until the task is done
    private int focusMinutes;           // total Pomodoro time spent on this task
    private final List<String> tags = new ArrayList<>();
    private final List<SubTask> subTasks = new ArrayList<>();

    // ------------------------------------------------------------------ constructors

    /** Quickest way to create a task. */
    public Task(String title) {
        this(title, Category.OTHER, Priority.MEDIUM, null);
    }

    /** Overloaded constructor with the most common fields. */
    public Task(String title, Category category, Priority priority, LocalDate dueDate) {
        this(0, title, "", category, priority, Status.PENDING, dueDate, null, LocalDateTime.now());
    }

    /** Full constructor. Protected so only this package and sub-classes can use it. */
    protected Task(int id, String title, String notes, Category category, Priority priority,
                   Status status, LocalDate dueDate, LocalTime dueTime, LocalDateTime createdAt) {
        super(id, title, createdAt);
        this.notes = notes;
        this.category = category;
        this.priority = priority;
        this.status = status;
        this.dueDate = dueDate;
        this.dueTime = dueTime;
    }

    // ------------------------------------------------------------------ factories

    /** Factory: picks the right class (Task or RecurringTask) depending on the recurrence. */
    public static Task restore(int id, String title, String notes, Category category, Priority priority,
                               Status status, LocalDate dueDate, LocalTime dueTime,
                               Recurrence recurrence, LocalDateTime createdAt) {
        return recurrence == Recurrence.NONE
                ? new Task(id, title, notes, category, priority, status, dueDate, dueTime, createdAt)
                : new RecurringTask(id, title, notes, category, priority, status, dueDate, dueTime,
                                    createdAt, recurrence);
    }

    /** Returns a deep copy. All edits in the application are made on copies (needed for undo). */
    public Task copy() {
        return withRecurrence(getRecurrence());
    }

    /** Returns a deep copy that has a (possibly different) recurrence rule. */
    public Task withRecurrence(Recurrence recurrence) {
        Task t = restore(getId(), getTitle(), notes, category, priority, status, dueDate, dueTime,
                recurrence, getCreatedAt());
        t.completedAt = completedAt;
        t.focusMinutes = focusMinutes;
        t.tags.addAll(tags);
        for (SubTask s : subTasks) {
            t.subTasks.add(s.copy());
        }
        return t;
    }

    // ------------------------------------------------------------------ Completable

    @Override
    public void markComplete() {
        status = Status.COMPLETED;
        completedAt = LocalDateTime.now();
    }

    @Override
    public void reopen() {
        status = Status.PENDING;
        completedAt = null;
    }

    @Override
    public boolean isCompleted() {
        return status == Status.COMPLETED;
    }

    /** Polymorphism hook: normal tasks never repeat, RecurringTask overrides this. */
    public Optional<Task> spawnNext() {
        return Optional.empty();
    }

    public Recurrence getRecurrence() {
        return Recurrence.NONE;
    }

    // ------------------------------------------------------------------ Entry (overridden)

    @Override
    public String describe() {
        String due = dueDate == null ? "no due date" : "due " + dueDate;
        return String.format("%s [%s | %s] %s", getTitle(), category, priority, due);
    }

    @Override
    public int urgencyScore() {
        if (isCompleted()) {
            return 0;
        }
        int score = priority.getWeight() * 20;
        if (dueDate != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), dueDate);
            if (days < 0) {
                score += 100 + (int) Math.min(-days, 30) * 2;
            } else if (days == 0) {
                score += 80;
            } else if (days <= 2) {
                score += 50;
            } else if (days <= 7) {
                score += 25;
            } else {
                score += 5;
            }
        }
        if (status == Status.IN_PROGRESS) {
            score += 10;
        }
        return score;
    }

    // ------------------------------------------------------------------ date helpers

    /** Combines date and time; a date without a time means "end of that day". */
    public LocalDateTime getDueDateTime() {
        if (dueDate == null) {
            return null;
        }
        return LocalDateTime.of(dueDate, dueTime != null ? dueTime : LocalTime.of(23, 59));
    }

    public boolean isOverdue() {
        LocalDateTime due = getDueDateTime();
        return !isCompleted() && due != null && due.isBefore(LocalDateTime.now());
    }

    /** Uses the wrapper class Long so that "no due date" can be expressed as null. */
    public Long minutesUntilDue() {
        LocalDateTime due = getDueDateTime();
        if (due == null) {
            return null;
        }
        return ChronoUnit.MINUTES.between(LocalDateTime.now(), due);
    }

    // ------------------------------------------------------------------ sub-tasks (recursion)

    public int totalSubTasks() {
        int total = 0;
        for (SubTask s : subTasks) {
            total += s.countAll();
        }
        return total;
    }

    public int doneSubTasks() {
        int total = 0;
        for (SubTask s : subTasks) {
            total += s.countDone();
        }
        return total;
    }

    /** Uses the static method of the interface Completable. */
    public int subTaskPercent() {
        return Completable.percent(doneSubTasks(), totalSubTasks());
    }

    public boolean removeSubTask(SubTask target) {
        if (subTasks.remove(target)) {
            return true;
        }
        for (SubTask s : subTasks) {
            if (s.removeDescendant(target)) {
                return true;
            }
        }
        return false;
    }

    public void addFocusMinutes(int minutes) {
        this.focusMinutes += minutes;
    }

    // ------------------------------------------------------------------ Comparable

    /** Natural order: earliest due date first, then highest priority first. */
    @Override
    public int compareTo(Task other) {
        LocalDateTime a = getDueDateTime();
        LocalDateTime b = other.getDueDateTime();
        if (a != null && b != null) {
            int byDate = a.compareTo(b);
            if (byDate != 0) {
                return byDate;
            }
        } else if (a != null) {
            return -1;
        } else if (b != null) {
            return 1;
        }
        return Integer.compare(other.priority.getWeight(), priority.getWeight());
    }

    // ------------------------------------------------------------------ getters / setters

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalTime getDueTime() { return dueTime; }
    public void setDueTime(LocalTime dueTime) { this.dueTime = dueTime; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public int getFocusMinutes() { return focusMinutes; }
    public void setFocusMinutes(int focusMinutes) { this.focusMinutes = focusMinutes; }
    public List<String> getTags() { return tags; }
    public List<SubTask> getSubTasks() { return subTasks; }
}

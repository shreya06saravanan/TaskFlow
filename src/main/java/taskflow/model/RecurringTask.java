package taskflow.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

/**
 * A task that repeats (daily / weekly / monthly).
 * Demonstrates: single-level inheritance, super(...) constructor chaining,
 * method overriding with @Override and runtime polymorphism - the TaskManager
 * simply calls spawnNext() on a Task and the correct version runs.
 */
public class RecurringTask extends Task {

    private final Recurrence recurrence;

    public RecurringTask(int id, String title, String notes, Category category, Priority priority,
                         Status status, LocalDate dueDate, LocalTime dueTime,
                         LocalDateTime createdAt, Recurrence recurrence) {
        super(id, title, notes, category, priority, status, dueDate, dueTime, createdAt); // constructor chaining
        this.recurrence = recurrence;
    }

    @Override
    public Recurrence getRecurrence() {
        return recurrence;
    }

    /** Builds the next occurrence: same details, new due date, fresh sub-task checklist. */
    @Override
    public Optional<Task> spawnNext() {
        LocalDate base = getDueDate() != null ? getDueDate() : LocalDate.now();
        LocalDate next = base;
        // do-while: move forward at least once, and keep going until the date is not in the past
        do {
            next = recurrence.next(next);
        } while (next.isBefore(LocalDate.now()));
        RecurringTask copy = new RecurringTask(0, getTitle(), getNotes(), getCategory(), getPriority(),
                Status.PENDING, next, getDueTime(), LocalDateTime.now(), recurrence);
        copy.getTags().addAll(getTags());
        for (SubTask s : getSubTasks()) {
            SubTask fresh = s.copy();
            fresh.setDone(false);
            copy.getSubTasks().add(fresh);
        }
        return Optional.of(copy);
    }

    @Override
    public String describe() {
        return super.describe() + " (repeats: " + recurrence.getLabel().toLowerCase() + ")";
    }

    @Override
    public int urgencyScore() {
        // routines should not be forgotten, so they get a small bonus
        return isCompleted() ? 0 : super.urgencyScore() + 5;
    }
}

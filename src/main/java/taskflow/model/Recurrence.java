package taskflow.model;

import java.time.LocalDate;

/** How often a task repeats. Knows how to compute the next due date. */
public enum Recurrence {
    NONE("Does not repeat"),
    DAILY("Every day"),
    WEEKLY("Every week"),
    MONTHLY("Every month");

    private final String label;

    Recurrence(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    /** Returns the date of the next occurrence after {@code from}. */
    public LocalDate next(LocalDate from) {
        switch (this) {
            case DAILY:
                return from.plusDays(1);
            case WEEKLY:
                return from.plusWeeks(1);
            case MONTHLY:
                return from.plusMonths(1);
            default:
                return from;
        }
    }

    @Override
    public String toString() {
        return label;
    }
}

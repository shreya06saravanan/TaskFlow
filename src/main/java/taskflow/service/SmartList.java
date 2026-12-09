package taskflow.service;

import taskflow.model.Task;

import java.time.LocalDate;

/**
 * Enumeration with CONSTANT-SPECIFIC METHOD BODIES (Module V): every constant
 * overrides the abstract method matches() with its own rule.
 */
public enum SmartList {
    ALL("All Tasks") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            return true;
        }
    },
    TODAY("Today") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            return !t.isCompleted() && today.equals(t.getDueDate());
        }
    },
    UPCOMING("Next 7 Days") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            LocalDate d = t.getDueDate();
            return !t.isCompleted() && d != null && d.isAfter(today) && !d.isAfter(today.plusDays(7));
        }
    },
    OVERDUE("Overdue") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            return t.isOverdue();
        }
    },
    NO_DATE("No Date") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            return !t.isCompleted() && t.getDueDate() == null;
        }
    },
    COMPLETED("Completed") {
        @Override
        public boolean matches(Task t, LocalDate today) {
            return t.isCompleted();
        }
    };

    private final String label;

    SmartList(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public abstract boolean matches(Task t, LocalDate today);

    @Override
    public String toString() {
        return label;
    }
}

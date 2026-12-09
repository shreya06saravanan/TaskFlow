package taskflow.service;

import taskflow.model.Task;

import java.util.Comparator;

/** Sorting strategies. Each constant supplies a Comparator (generic functional interface). */
public enum SortMode {
    SMART("Smart (urgency)"),
    DUE_DATE("Due date"),
    PRIORITY("Priority"),
    TITLE("Title A-Z"),
    NEWEST("Newest first");

    private final String label;

    SortMode(String label) {
        this.label = label;
    }

    public Comparator<Task> comparator() {
        switch (this) {
            case SMART:
                return (a, b) -> Integer.compare(b.urgencyScore(), a.urgencyScore());
            case DUE_DATE:
                return Comparator.naturalOrder();          // uses Task.compareTo
            case PRIORITY:
                return (a, b) -> Integer.compare(b.getPriority().getWeight(), a.getPriority().getWeight());
            case TITLE:
                return (a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle());
            default:
                return (a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt());
        }
    }

    @Override
    public String toString() {
        return label;
    }
}

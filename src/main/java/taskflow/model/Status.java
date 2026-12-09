package taskflow.model;

/** Life-cycle of a task. These three values are also the three columns of the Kanban board. */
public enum Status {
    PENDING("To Do"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Done");

    private final String label;

    Status(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    @Override
    public String toString() {
        return label;
    }
}

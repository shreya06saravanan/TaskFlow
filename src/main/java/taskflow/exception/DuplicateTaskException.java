package taskflow.exception;

/** Thrown when a task with the same title and due date already exists. */
public class DuplicateTaskException extends TaskException {

    public DuplicateTaskException(String title) {
        super("A pending task called \"" + title + "\" with the same due date already exists.");
    }
}

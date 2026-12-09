package taskflow.exception;

/**
 * UNCHECKED exception (extends RuntimeException). Looking up an id that does not
 * exist is a programming error, so callers are not forced to catch it.
 */
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(int id) {
        super("No task with id " + id);
    }
}

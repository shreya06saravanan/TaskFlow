package taskflow.exception;

/**
 * Root of the application's own CHECKED exception hierarchy (Module IV).
 * Because it extends Exception, the compiler forces callers to catch or declare it.
 */
public class TaskException extends Exception {

    public TaskException(String message) {
        super(message);
    }

    public TaskException(String message, Throwable cause) {
        super(message, cause);
    }
}

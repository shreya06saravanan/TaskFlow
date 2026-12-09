package taskflow.exception;

/** Thrown when user input fails validation (blank title, bad time, ...). */
public class InvalidTaskException extends TaskException {

    private final String field;

    public InvalidTaskException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Which input field caused the problem - the UI can highlight it. */
    public String getField() {
        return field;
    }
}

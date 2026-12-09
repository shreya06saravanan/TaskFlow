package taskflow.exception;

/** Wraps low-level java.sql.SQLException so the UI never has to know about JDBC. */
public class DatabaseException extends TaskException {

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }

    public DatabaseException(String message) {
        super(message);
    }
}

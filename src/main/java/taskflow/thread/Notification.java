package taskflow.thread;

import java.time.LocalTime;

/** An immutable message travelling from the reminder thread to the dispatcher thread. */
public final class Notification {

    /** Enumeration used to colour the pop-up. */
    public enum Level { INFO, WARNING, URGENT }

    private final String title;
    private final String message;
    private final Level level;
    private final LocalTime time = LocalTime.now().withNano(0);

    public Notification(String title, String message, Level level) {
        this.title = title;
        this.message = message;
        this.level = level;
    }

    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Level getLevel() { return level; }
    public LocalTime getTime() { return time; }
}

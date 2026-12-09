package taskflow.model;

import java.time.LocalDateTime;

/**
 * Abstract base class (Module III). Anything stored in the application has an id,
 * a title and a creation time. Sub-classes must say how they describe themselves
 * and how urgent they are - which is resolved at run time (dynamic dispatch).
 */
public abstract class Entry {

    private int id;
    private String title;
    private final LocalDateTime createdAt;

    protected Entry(int id, String title, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.createdAt = createdAt;
    }

    /** Abstract method: every concrete entry builds its own one-line summary. */
    public abstract String describe();

    /** Abstract method: bigger number = needs attention sooner. */
    public abstract int urgencyScore();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    /** final method: sub-classes may NOT override it, so every entry is labelled the same way. */
    public final String label() {
        return "#" + id + " " + title;
    }

    @Override
    public String toString() {
        return label();
    }
}

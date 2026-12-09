package taskflow.ui;

/** Implemented by every panel that must redraw itself when the task data changes. */
public interface Refreshable {
    void refresh();
}

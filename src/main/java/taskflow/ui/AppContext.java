package taskflow.ui;

import taskflow.model.Task;
import taskflow.service.TaskManager;
import taskflow.thread.Notification;

import java.time.LocalDate;

/**
 * What a panel is allowed to ask of the main window. Panels depend on this interface only
 * (abstraction), so they do not need to know about MainView.
 */
public interface AppContext {

    TaskManager manager();

    void toast(String message, Notification.Level level);

    void showError(Throwable error);

    /** Switch to the Tasks tab and show the task in the editor. */
    void openTask(Task task);

    /** Switch to the Tasks tab and prepare an empty editor. */
    void newTask(LocalDate presetDate);

    void startFocus(Task task);

    default void toast(String message) {
        toast(message, Notification.Level.INFO);
    }
}

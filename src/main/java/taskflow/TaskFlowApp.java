package taskflow;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import taskflow.db.DatabaseManager;
import taskflow.db.InMemoryRepository;
import taskflow.db.JdbcTaskRepository;
import taskflow.db.Repository;
import taskflow.exception.DatabaseException;
import taskflow.model.Task;
import taskflow.service.SettingsStore;
import taskflow.service.TaskManager;
import taskflow.ui.Dialogs;
import taskflow.ui.MainView;
import taskflow.ui.Theme;
import taskflow.ui.UiKit;

/**
 * JavaFX entry class. Inheritance: TaskFlowApp EXTENDS Application and OVERRIDES start() and stop().
 * The whole interface is created in Java code - no FXML, CSS, HTML or JavaScript.
 */
public class TaskFlowApp extends Application {

    private MainView view;

    @Override
    public void start(Stage stage) {
        // Anything that escapes every try/catch (an "uncaught exception") ends up here instead of
        // silently killing a thread.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            System.err.println("Uncaught exception in " + thread.getName() + ": " + error);
            if (view != null) {
                view.toast("Unexpected error: " + error.getMessage(), taskflow.thread.Notification.Level.URGENT);
            }
        });
        SettingsStore settings = new SettingsStore();
        UiKit.setTheme(Theme.fromName(settings.get("theme", "OCEAN")));

        String warning = null;
        Repository<Task, Integer> repository;
        try {
            String file = System.getProperty("taskflow.db");
            DatabaseManager db = file == null ? DatabaseManager.getInstance()
                                              : DatabaseManager.configure("jdbc:sqlite:" + file);
            db.initialise();
            repository = new JdbcTaskRepository(db);
        } catch (DatabaseException e) {
            repository = new InMemoryRepository();       // polymorphism: same interface, different class
            warning = e.getMessage() + "\n\nTaskFlow will keep running, but your tasks will NOT be saved.";
        }

        TaskManager manager = new TaskManager(repository);
        try {
            manager.load();
        } catch (DatabaseException e) {
            warning = e.getMessage();
        }

        view = new MainView(stage, manager, settings);
        Scene scene = new Scene(view.getRoot(), 1380, 840);
        stage.setTitle("TaskFlow - Smart To-Do Manager");
        stage.setMinWidth(1120);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
        view.startThreads();
        view.showWelcomeIfEmpty();

        if (warning != null) {
            final String text = warning;
            Platform.runLater(() -> Dialogs.warn("Storage problem", text));
        }
    }

    @Override
    public void stop() {
        if (view != null) {
            view.shutdown();
        }
    }

    public MainView getView() {
        return view;
    }
}

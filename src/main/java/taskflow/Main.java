package taskflow;

import javafx.application.Application;

/** Plain launcher class (does not extend Application) so the app also starts from a runnable jar. */
public class Main {

    public static void main(String[] args) {
        Application.launch(TaskFlowApp.class, args);
    }
}

package taskflow.service;

import taskflow.exception.TaskException;
import taskflow.model.Task;

import java.util.ArrayList;
import java.util.List;

/**
 * Concrete commands as static nested classes (all implement the Command interface).
 * They use package-private methods of TaskManager (access control, Module II).
 */
final class Commands {

    private Commands() { }

    static class Add implements Command {
        private final TaskManager manager;
        private final Task task;

        Add(TaskManager manager, Task task) {
            this.manager = manager;
            this.task = task;
        }

        @Override
        public void execute() throws TaskException { manager.insertRaw(task); }

        @Override
        public void undo() throws TaskException { manager.removeRaw(task); }

        @Override
        public String label() { return "Add \"" + task.getTitle() + "\""; }
    }

    static class Delete implements Command {
        private final TaskManager manager;
        private final List<Task> tasks;

        Delete(TaskManager manager, List<Task> tasks) {
            this.manager = manager;
            this.tasks = new ArrayList<>(tasks);
        }

        @Override
        public void execute() throws TaskException {
            for (Task t : tasks) {
                manager.removeRaw(t);
            }
        }

        @Override
        public void undo() throws TaskException {
            for (Task t : tasks) {
                manager.insertRaw(t);
            }
        }

        @Override
        public String label() {
            return tasks.size() == 1 ? "Delete \"" + tasks.get(0).getTitle() + "\"" : "Delete " + tasks.size() + " tasks";
        }
    }

    static class Replace implements Command {
        private final TaskManager manager;
        private final Task before;
        private final Task after;
        private final String label;

        Replace(TaskManager manager, Task before, Task after, String label) {
            this.manager = manager;
            this.before = before;
            this.after = after;
            this.label = label;
        }

        @Override
        public void execute() throws TaskException { manager.replaceRaw(after); }

        @Override
        public void undo() throws TaskException { manager.replaceRaw(before); }

        @Override
        public String label() { return label; }
    }

    static class Composite implements Command {
        private final String label;
        private final List<Command> parts;

        Composite(String label, List<Command> parts) {
            this.label = label;
            this.parts = parts;
        }

        @Override
        public void execute() throws TaskException {
            for (Command c : parts) {
                c.execute();
            }
        }

        @Override
        public void undo() throws TaskException {
            for (int i = parts.size() - 1; i >= 0; i--) {   // reverse order
                parts.get(i).undo();
            }
        }

        @Override
        public String label() { return label; }
    }
}

package taskflow.service;

import taskflow.exception.TaskException;

/**
 * Command pattern interface. Every user action that changes data is wrapped in a Command
 * so it can be undone and redone.
 */
public interface Command {

    void execute() throws TaskException;

    void undo() throws TaskException;

    String label();
}

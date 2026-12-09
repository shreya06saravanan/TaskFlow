package taskflow.service;

import java.util.LinkedList;

/** Two stacks built on LinkedList (Module III - Collections) give unlimited undo / redo. */
public class UndoManager {

    private final LinkedList<Command> undoStack = new LinkedList<>();
    private final LinkedList<Command> redoStack = new LinkedList<>();

    public void record(Command c) {
        undoStack.push(c);
        redoStack.clear();          // a new action invalidates the redo history
    }

    public Command popUndo() {
        return undoStack.isEmpty() ? null : undoStack.pop();
    }

    public Command popRedo() {
        return redoStack.isEmpty() ? null : redoStack.pop();
    }

    public void pushUndo(Command c) { undoStack.push(c); }

    public void pushRedo(Command c) { redoStack.push(c); }

    public boolean canUndo() { return !undoStack.isEmpty(); }

    public boolean canRedo() { return !redoStack.isEmpty(); }

    public String undoLabel() { return undoStack.isEmpty() ? "" : undoStack.peek().label(); }

    public String redoLabel() { return redoStack.isEmpty() ? "" : redoStack.peek().label(); }
}

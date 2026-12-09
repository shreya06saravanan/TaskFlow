package taskflow.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A checklist item. Sub-tasks can contain further sub-tasks, so they form a tree.
 * The counting and removing methods are RECURSIVE (Module II).
 */
public class SubTask {

    private String text;
    private boolean done;
    private final List<SubTask> children = new ArrayList<>();

    public SubTask(String text) {
        this(text, false);
    }

    public SubTask(String text, boolean done) {
        this.text = text;
        this.done = done;
    }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public List<SubTask> getChildren() { return children; }

    public void addChild(SubTask child) {
        children.add(child);
    }

    /** Recursion: removes {@code target} from anywhere below this node. */
    public boolean removeDescendant(SubTask target) {
        if (children.remove(target)) {
            return true;
        }
        for (SubTask child : children) {
            if (child.removeDescendant(target)) {
                return true;
            }
        }
        return false;
    }

    /** Recursion: number of nodes in this sub-tree (this node + all descendants). */
    public int countAll() {
        int total = 1;
        for (SubTask child : children) {
            total += child.countAll();
        }
        return total;
    }

    /** Recursion: number of finished nodes in this sub-tree. */
    public int countDone() {
        int total = done ? 1 : 0;
        for (SubTask child : children) {
            total += child.countDone();
        }
        return total;
    }

    /** Recursion: deep copy so that edits never leak into the original. */
    public SubTask copy() {
        SubTask clone = new SubTask(text, done);
        for (SubTask child : children) {
            clone.addChild(child.copy());
        }
        return clone;
    }

    @Override
    public String toString() {
        return text;
    }
}

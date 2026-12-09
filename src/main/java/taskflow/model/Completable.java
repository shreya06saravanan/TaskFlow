package taskflow.model;

/**
 * Interface (Module III) for anything that can be finished.
 * Shows an abstract contract, a default method and a static method.
 */
public interface Completable {

    void markComplete();

    void reopen();

    boolean isCompleted();

    /** default method: shared behaviour that implementers get for free. */
    default String statusSymbol() {
        return isCompleted() ? "\u2713" : "\u25CB";
    }

    /** static interface method: a utility that belongs to the interface itself. */
    static int percent(int done, int total) {
        return total == 0 ? 0 : (done * 100) / total;
    }
}

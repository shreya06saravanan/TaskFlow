package taskflow.service;

import taskflow.db.Repository;
import taskflow.exception.DatabaseException;
import taskflow.exception.DuplicateTaskException;
import taskflow.exception.TaskException;
import taskflow.exception.TaskNotFoundException;
import taskflow.model.Status;
import taskflow.model.Task;
import taskflow.util.Validator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Business layer. All screens talk to this class; it validates data, stores it through the
 * Repository interface, keeps the undo history and tells the screens when something changed.
 *
 * Mutating methods are synchronized because background threads (reminders, auto-backup)
 * read the same task list while the UI thread edits it (Module V - synchronization).
 */
public class TaskManager {

    private static final int ACTIVITY_LIMIT = 40;

    private final Repository<Task, Integer> repository;       // final: assigned once
    private final List<Task> tasks = new ArrayList<>();
    private final UndoManager undo = new UndoManager();
    private final List<Runnable> listeners = new ArrayList<>();
    private final LinkedList<String> activity = new LinkedList<>();

    public TaskManager(Repository<Task, Integer> repository) {
        this.repository = repository;
    }

    // ------------------------------------------------------------------ events

    /** Observer pattern: screens register a Runnable that is called after every change. */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void fireChanged() {
        for (Runnable r : new ArrayList<>(listeners)) {
            r.run();
        }
    }

    // ------------------------------------------------------------------ loading / reading

    public synchronized void load() throws DatabaseException {
        tasks.clear();
        tasks.addAll(repository.findAll());
        log("Loaded " + tasks.size() + " tasks from " + repository.name());
        fireChangedLater();
    }

    private void fireChangedLater() {
        fireChanged();
    }

    /** A copy of the list: callers on other threads can iterate it safely. */
    public synchronized List<Task> getAll() {
        return new ArrayList<>(tasks);
    }

    /** Overloaded: filtered AND sorted view. */
    public synchronized List<Task> getTasks(TaskFilter filter, SortMode sort) {
        List<Task> result = new ArrayList<>();
        for (Task t : tasks) {
            if (filter.matches(t)) {
                result.add(t);
            }
        }
        Collections.sort(result, sort.comparator());
        return result;
    }

    public synchronized int size() {
        return tasks.size();
    }

    /** Throws the UNCHECKED TaskNotFoundException when the id is unknown. */
    public synchronized Task findById(int id) {
        for (var t : tasks) {                          // var inside a for-each loop
            if (t.getId() == id) {
                return t;
            }
        }
        throw new TaskNotFoundException(id);
    }

    public String getStorageName() {
        return repository.name();
    }

    // ------------------------------------------------------------------ user actions

    public Task add(Task task) throws TaskException {
        Validator.validate(task);
        checkDuplicate(task);
        run(new Commands.Add(this, task));
        return task;
    }

    /** Replaces the stored task that has the same id as {@code edited}. */
    public void update(Task edited, String label) throws TaskException {
        Validator.validate(edited);
        checkDuplicate(edited);
        Task before = findById(edited.getId());
        run(new Commands.Replace(this, before, edited, label));
    }

    public void delete(List<Task> victims) throws TaskException {
        if (victims.isEmpty()) {
            return;
        }
        run(new Commands.Delete(this, victims));
    }

    /**
     * Completes a task. If it is a RecurringTask, spawnNext() returns the next occurrence
     * (dynamic dispatch) and it is added in the same undoable step.
     *
     * @return the newly created next occurrence, if any
     */
    public Optional<Task> complete(Task task) throws TaskException {
        Task before = findById(task.getId());
        Task after = before.copy();
        after.markComplete();
        List<Command> parts = new ArrayList<>();
        parts.add(new Commands.Replace(this, before, after, "Complete \"" + after.getTitle() + "\""));
        Optional<Task> next = after.spawnNext();
        if (next.isPresent()) {
            parts.add(new Commands.Add(this, next.get()));
        }
        run(new Commands.Composite("Complete \"" + after.getTitle() + "\"", parts));
        return next;
    }

    public void reopen(Task task) throws TaskException {
        Task before = findById(task.getId());
        Task after = before.copy();
        after.reopen();
        run(new Commands.Replace(this, before, after, "Reopen \"" + after.getTitle() + "\""));
    }

    public void setStatus(Task task, Status status) throws TaskException {
        if (task.getStatus() == status) {
            return;
        }
        if (status == Status.COMPLETED) {
            complete(task);
            return;
        }
        Task before = findById(task.getId());
        Task after = before.copy();
        if (before.isCompleted()) {
            after.reopen();
        }
        after.setStatus(status);
        run(new Commands.Replace(this, before, after, "Move \"" + after.getTitle() + "\" to " + status));
    }

    /** Marks many tasks as done in one go. Returns how many were completed. */
    public int completeAll(List<Task> selection) throws TaskException {
        int count = 0;
        for (Task t : selection) {
            if (!t.isCompleted()) {
                complete(t);
                count++;
            }
        }
        return count;
    }

    /** Called by the Pomodoro timer. Not part of the undo history. */
    public void addFocusMinutes(int taskId, int minutes) throws TaskException {
        synchronized (this) {
            Task copy = findById(taskId).copy();
            copy.addFocusMinutes(minutes);
            replaceRaw(copy);
            log("Focused " + minutes + " min on \"" + copy.getTitle() + "\"");
        }
        fireChanged();
    }

    // ------------------------------------------------------------------ undo / redo

    public synchronized boolean canUndo() { return undo.canUndo(); }

    public synchronized boolean canRedo() { return undo.canRedo(); }

    public synchronized String undoLabel() { return undo.undoLabel(); }

    public synchronized String redoLabel() { return undo.redoLabel(); }

    public String undo() throws TaskException {
        String label;
        synchronized (this) {
            Command c = undo.popUndo();
            if (c == null) {
                return null;
            }
            c.undo();
            undo.pushRedo(c);
            label = c.label();
            log("Undo: " + label);
        }
        fireChanged();
        return label;
    }

    public String redo() throws TaskException {
        String label;
        synchronized (this) {
            Command c = undo.popRedo();
            if (c == null) {
                return null;
            }
            c.execute();
            undo.pushUndo(c);
            label = c.label();
            log("Redo: " + label);
        }
        fireChanged();
        return label;
    }

    // ------------------------------------------------------------------ import

    /**
     * Imports tasks inside ONE database transaction (all or nothing).
     * Duplicates (same title + due date) are skipped.
     */
    public int importTasks(List<Task> incoming) throws TaskException {
        int added;
        synchronized (this) {
            List<Task> fresh = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Task t : tasks) {
                seen.add(keyOf(t));
            }
            for (Task t : incoming) {
                Validator.validate(t);
                if (seen.add(keyOf(t))) {
                    t.setId(0);
                    fresh.add(t);
                }
            }
            repository.saveAll(fresh);            // throws -> rollback -> nothing added to memory
            tasks.addAll(fresh);
            added = fresh.size();
            log("Imported " + added + " tasks");
        }
        fireChanged();
        return added;
    }

    private static String keyOf(Task t) {
        return t.getTitle().trim().toLowerCase() + "|" + t.getDueDate();
    }

    // ------------------------------------------------------------------ statistics

    public synchronized Stats computeStats() {
        Stats s = new Stats();
        LocalDate today = LocalDate.now();
        Set<LocalDate> doneDays = new HashSet<>();
        for (int i = 6; i >= 0; i--) {
            s.completedPerDay.put(today.minusDays(i), 0);
        }
        for (Task t : tasks) {
            s.total++;
            s.focusMinutes += t.getFocusMinutes();
            s.byCategory.put(t.getCategory(), s.byCategory.getOrDefault(t.getCategory(), 0) + 1);
            if (t.isCompleted()) {
                s.completed++;
                if (t.getCompletedAt() != null) {
                    LocalDate d = t.getCompletedAt().toLocalDate();
                    doneDays.add(d);
                    if (s.completedPerDay.containsKey(d)) {
                        s.completedPerDay.put(d, s.completedPerDay.get(d) + 1);   // autoboxing / unboxing
                    }
                }
                continue;
            }
            s.openByPriority.merge(t.getPriority(), 1, Integer::sum);
            if (t.getStatus() == Status.IN_PROGRESS) {
                s.inProgress++;
            } else {
                s.pending++;
            }
            if (t.isOverdue()) {
                s.overdue++;
            }
            if (today.equals(t.getDueDate())) {
                s.dueToday++;
            }
        }
        s.completionRate = s.total == 0 ? 0.0 : (double) s.completed / s.total;
        LocalDate day = doneDays.contains(today) ? today : today.minusDays(1);
        while (doneDays.contains(day)) {
            s.streakDays++;
            day = day.minusDays(1);
        }
        return s;
    }

    // ------------------------------------------------------------------ activity log

    public synchronized List<String> getActivity() {
        return new ArrayList<>(activity);
    }

    private void log(String message) {
        activity.addFirst(LocalDateTime.now().toLocalTime().withNano(0) + "  " + message);
        while (activity.size() > ACTIVITY_LIMIT) {
            activity.removeLast();
        }
    }

    // ------------------------------------------------------------------ internals

    private void run(Command c) throws TaskException {
        synchronized (this) {
            c.execute();
            undo.record(c);
            log(c.label());
        }
        fireChanged();
    }

    private void checkDuplicate(Task candidate) throws DuplicateTaskException {
        if (candidate.isCompleted()) {
            return;
        }
        synchronized (this) {
            for (Task t : tasks) {
                boolean sameTask = t.getId() == candidate.getId() && candidate.getId() != 0;
                if (!sameTask && !t.isCompleted()
                        && t.getTitle().equalsIgnoreCase(candidate.getTitle().trim())
                        && java.util.Objects.equals(t.getDueDate(), candidate.getDueDate())) {
                    throw new DuplicateTaskException(candidate.getTitle());
                }
            }
        }
    }

    // package-private: only the Commands class (same package) may call these

    synchronized void insertRaw(Task task) throws DatabaseException {
        repository.save(task);
        tasks.add(task);
    }

    synchronized void removeRaw(Task task) throws DatabaseException {
        repository.deleteById(task.getId());
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).getId() == task.getId()) {
                tasks.remove(i);
                break;
            }
        }
    }

    synchronized void replaceRaw(Task task) throws DatabaseException {
        repository.update(task);
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).getId() == task.getId()) {
                tasks.set(i, task);
                return;
            }
        }
        throw new TaskNotFoundException(task.getId());
    }
}

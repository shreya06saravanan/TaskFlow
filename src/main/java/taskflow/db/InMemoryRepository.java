package taskflow.db;

import taskflow.model.Task;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Fallback storage used when no database driver is available. Data is lost on exit. */
public class InMemoryRepository implements Repository<Task, Integer> {

    private final Map<Integer, Task> store = new TreeMap<>();
    private int nextId = 1;

    @Override
    public synchronized Task save(Task item) {
        if (item.getId() <= 0) {
            item.setId(nextId);
        }
        nextId = Math.max(nextId, item.getId() + 1);   // autoboxing happens in store.put
        store.put(item.getId(), item);
        return item;
    }

    @Override
    public synchronized void update(Task item) {
        store.put(item.getId(), item);
    }

    @Override
    public synchronized boolean deleteById(Integer id) {
        return store.remove(id) != null;
    }

    @Override
    public synchronized Optional<Task> findById(Integer id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public synchronized List<Task> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public synchronized int saveAll(List<Task> items) {
        for (Task t : items) {
            save(t);
        }
        return items.size();
    }

    @Override
    public String name() {
        return "In-memory (not saved)";
    }
}

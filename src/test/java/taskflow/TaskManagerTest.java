package taskflow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import taskflow.db.InMemoryRepository;
import taskflow.exception.*;
import taskflow.model.*;
import taskflow.service.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TaskManagerTest {

    private TaskManager manager;

    @BeforeEach
    void setUp() {
        manager = new TaskManager(new InMemoryRepository());
    }

    @Test
    void addRejectsBlankTitle() {
        InvalidTaskException e = assertThrows(InvalidTaskException.class, () -> manager.add(new Task("   ")));
        assertEquals("title", e.getField());
    }

    @Test
    void addRejectsDuplicates() throws Exception {
        manager.add(new Task("Same", Category.WORK, Priority.LOW, LocalDate.now()));
        assertThrows(DuplicateTaskException.class,
                () -> manager.add(new Task("same", Category.WORK, Priority.HIGH, LocalDate.now())));
    }

    @Test
    void unknownIdThrowsUncheckedException() {
        assertThrows(TaskNotFoundException.class, () -> manager.findById(999));
    }

    @Test
    void undoAndRedoAdd() throws Exception {
        manager.add(new Task("A"));
        assertEquals(1, manager.size());
        manager.undo();
        assertEquals(0, manager.size());
        manager.redo();
        assertEquals(1, manager.size());
    }

    @Test
    void undoDeleteRestoresTaskWithSameId() throws Exception {
        Task t = manager.add(new Task("keep me"));
        int id = t.getId();
        manager.delete(List.of(t));
        assertEquals(0, manager.size());
        manager.undo();
        assertEquals(id, manager.findById(id).getId());
    }

    @Test
    void completingRecurringTaskCreatesNextOne() throws Exception {
        Task t = Task.restore(0, "Daily review", "", Category.PERSONAL, Priority.MEDIUM, Status.PENDING,
                LocalDate.now(), null, Recurrence.DAILY, LocalDateTime.now());
        manager.add(t);
        Optional<Task> next = manager.complete(t);
        assertTrue(next.isPresent());
        assertEquals(2, manager.size());
        assertTrue(manager.findById(t.getId()).isCompleted());
        manager.undo();                                   // one undo reverses BOTH steps
        assertEquals(1, manager.size());
        assertFalse(manager.findById(t.getId()).isCompleted());
    }

    @Test
    void filterAndSort() throws Exception {
        manager.add(new Task("Pay fees", Category.FINANCE, Priority.CRITICAL, LocalDate.now().minusDays(1)));
        manager.add(new Task("Buy milk", Category.SHOPPING, Priority.LOW, LocalDate.now().plusDays(1)));
        TaskFilter f = new TaskFilter();
        f.setSmartList(SmartList.OVERDUE);
        assertEquals(1, manager.getTasks(f, SortMode.SMART).size());
        f.setSmartList(SmartList.ALL);
        f.setSearch("milk");
        assertEquals("Buy milk", manager.getTasks(f, SortMode.TITLE).get(0).getTitle());
    }

    @Test
    void statisticsAreComputed() throws Exception {
        Task a = manager.add(new Task("a", Category.STUDY, Priority.HIGH, LocalDate.now()));
        manager.add(new Task("b", Category.STUDY, Priority.LOW, LocalDate.now().minusDays(3)));
        manager.complete(a);
        Stats s = manager.computeStats();
        assertEquals(2, s.total);
        assertEquals(1, s.completed);
        assertEquals(1, s.overdue);
        assertEquals(1, s.streakDays);
        assertEquals(0.5, s.completionRate, 0.0001);
        assertEquals(2, s.byCategory.get(Category.STUDY));
    }
}

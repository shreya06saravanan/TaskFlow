package taskflow;

import org.junit.jupiter.api.Test;
import taskflow.model.*;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ModelTest {

    @Test
    void overdueTaskHasHigherUrgencyThanFutureTask() {
        Task late = new Task("late", Category.WORK, Priority.MEDIUM, LocalDate.now().minusDays(2));
        Task later = new Task("later", Category.WORK, Priority.MEDIUM, LocalDate.now().plusDays(10));
        assertTrue(late.urgencyScore() > later.urgencyScore());
        assertTrue(late.isOverdue());
        assertFalse(later.isOverdue());
    }

    @Test
    void completedTaskHasZeroUrgency() {
        Task t = new Task("x");
        t.markComplete();
        assertEquals(0, t.urgencyScore());
        assertTrue(t.isCompleted());
        t.reopen();
        assertFalse(t.isCompleted());
    }

    @Test
    void recursiveSubTaskCounting() {
        Task t = new Task("project");
        SubTask a = new SubTask("a", true);
        a.addChild(new SubTask("a1", true));
        a.addChild(new SubTask("a2", false));
        t.getSubTasks().add(a);
        t.getSubTasks().add(new SubTask("b"));
        assertEquals(4, t.totalSubTasks());
        assertEquals(2, t.doneSubTasks());
        assertEquals(50, t.subTaskPercent());
        assertTrue(t.removeSubTask(a.getChildren().get(1)));      // recursive removal
        assertEquals(3, t.totalSubTasks());
    }

    @Test
    void recurringTaskSpawnsNextOccurrence() {
        Task t = Task.restore(1, "gym", "", Category.HEALTH, Priority.LOW, Status.PENDING,
                LocalDate.now(), null, Recurrence.WEEKLY, java.time.LocalDateTime.now());
        assertTrue(t instanceof RecurringTask);
        Optional<Task> next = t.spawnNext();                       // dynamic dispatch
        assertTrue(next.isPresent());
        assertEquals(LocalDate.now().plusWeeks(1), next.get().getDueDate());
        assertEquals(Optional.empty(), new Task("plain").spawnNext());
    }

    @Test
    void copyIsDeep() {
        Task t = new Task("orig");
        t.getSubTasks().add(new SubTask("s"));
        Task c = t.copy();
        c.getSubTasks().get(0).setDone(true);
        assertFalse(t.getSubTasks().get(0).isDone());
    }

    @Test
    void interfaceStaticAndDefaultMethods() {
        assertEquals(0, Completable.percent(0, 0));
        assertEquals(33, Completable.percent(1, 3));
        Task t = new Task("x");
        assertEquals("\u25CB", t.statusSymbol());
    }

    @Test
    void enumHelpers() {
        assertEquals(Priority.CRITICAL, Priority.fromText("crit"));
        assertEquals(Priority.HIGH, Priority.valueOf("HIGH"));
        assertNull(Priority.fromText("banana"));
        assertEquals(Category.SHOPPING, Category.fromText("shop"));
        assertEquals(LocalDate.of(2026, 2, 28), Recurrence.MONTHLY.next(LocalDate.of(2026, 1, 31)));
    }
}

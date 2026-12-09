package taskflow;

import org.junit.jupiter.api.Test;
import taskflow.db.InMemoryRepository;
import taskflow.model.*;
import taskflow.service.TaskManager;
import taskflow.thread.*;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ThreadTest {

    @Test
    void producerConsumerThroughBoundedQueue() throws Exception {
        NotificationQueue q = new NotificationQueue(2);          // tiny buffer forces wait()/notifyAll()
        AtomicInteger received = new AtomicInteger();
        Thread consumer = new Thread(() -> {
            try {
                for (int i = 0; i < 20; i++) {
                    q.take();
                    received.incrementAndGet();
                }
            } catch (InterruptedException ignored) { }
        });
        Thread producer = new Thread(() -> {
            try {
                for (int i = 0; i < 20; i++) {
                    q.put(new Notification("t", "m" + i, Notification.Level.INFO));
                }
            } catch (InterruptedException ignored) { }
        });
        consumer.start();
        producer.start();
        producer.join(3000);
        consumer.join(3000);
        assertEquals(20, received.get());
        assertFalse(consumer.isAlive());
    }

    @Test
    void pomodoroCountsDownPausesAndCancels() throws Exception {
        AtomicInteger last = new AtomicInteger(-1);
        PomodoroTimer timer = new PomodoroTimer(PomodoroTimer.Phase.FOCUS, 3, last::set, () -> { });
        Thread t = new Thread(timer);
        t.start();
        Thread.sleep(1300);
        timer.pause();
        Thread.sleep(300);                         // let an in-flight sleep finish
        int frozen = last.get();
        Thread.sleep(1500);
        assertEquals(frozen, last.get(), "timer must not move while paused");
        timer.resume();
        timer.cancel();
        t.join(3000);
        assertFalse(t.isAlive());
    }

    @Test
    void pomodoroFinishesAndCallsBack() throws Exception {
        AtomicInteger finished = new AtomicInteger();
        PomodoroTimer timer = new PomodoroTimer(PomodoroTimer.Phase.BREAK, 1, s -> { }, finished::incrementAndGet);
        Thread t = new Thread(timer);
        t.start();
        t.join(4000);
        assertEquals(1, finished.get());
    }

    @Test
    void reminderThreadNotifiesAndCanBeSuspendedAndStopped() throws Exception {
        TaskManager m = new TaskManager(new InMemoryRepository());
        m.add(new Task("overdue one", Category.WORK, Priority.HIGH, LocalDate.now().minusDays(1)));
        NotificationQueue q = new NotificationQueue(10);
        ReminderThread r = new ReminderThread(m, q, 100);
        assertEquals(Thread.NORM_PRIORITY + 1, r.getPriority());
        r.start();
        Notification n = q.take();                                // blocks until the producer posts
        assertEquals("Overdue", n.getTitle());

        r.suspendReminders();
        Thread.sleep(400);
        assertEquals(Thread.State.WAITING, r.getState());         // parked in wait()
        r.resumeReminders();
        r.stopReminders();
        r.join(2000);
        assertFalse(r.isAlive());
    }
}

package taskflow.thread;

import taskflow.model.Task;
import taskflow.service.TaskManager;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Producer thread: scans the tasks every few seconds and posts a Notification for each task
 * that is overdue, due today or due within the lead time.
 *
 * Created by EXTENDING Thread. Supports suspend / resume / stop with a flag and wait()/notifyAll()
 * (the deprecated Thread.suspend()/resume()/stop() methods are unsafe and are not used).
 */
public class ReminderThread extends Thread {

    private final TaskManager manager;
    private final NotificationQueue queue;
    private final long intervalMillis;
    private final Object pauseLock = new Object();
    private final Set<String> alreadyNotified = Collections.synchronizedSet(new HashSet<>());

    private volatile boolean running = true;
    private volatile int leadMinutes = 30;
    private boolean suspended = false;            // guarded by pauseLock
    private volatile int scans = 0;

    public ReminderThread(TaskManager manager, NotificationQueue queue, long intervalMillis) {
        super("Reminder-Thread");
        this.manager = manager;
        this.queue = queue;
        this.intervalMillis = intervalMillis;
        setDaemon(true);
        setPriority(Thread.NORM_PRIORITY + 1);    // slightly above normal
    }

    @Override
    public void run() {
        while (running) {
            try {
                waitIfSuspended();
                if (!running) {
                    break;
                }
                scan();
                scans++;
                Thread.sleep(intervalMillis);
            } catch (InterruptedException e) {
                // interrupt() is how stopReminders() wakes a sleeping thread
                if (!running) {
                    break;
                }
            }
        }
    }

    private void scan() throws InterruptedException {
        List<Task> snapshot = manager.getAll();
        LocalDate today = LocalDate.now();
        for (Task t : snapshot) {
            if (t.isCompleted() || t.getDueDate() == null) {
                continue;
            }
            String key = t.getId() + "|" + t.getDueDate() + "|" + t.getDueTime();
            if (alreadyNotified.contains(key)) {
                continue;
            }
            Long minutes = t.minutesUntilDue();         // wrapper type
            Notification n = null;
            if (t.isOverdue()) {
                n = new Notification("Overdue", "\"" + t.getTitle() + "\" was due " + taskflow.util.DateUtil.friendly(t.getDueDate()).toLowerCase(),
                        Notification.Level.URGENT);
            } else if (t.getDueTime() != null && minutes != null && minutes <= leadMinutes) {
                n = new Notification("Due soon", "\"" + t.getTitle() + "\" is due in " + minutes + " min",
                        Notification.Level.WARNING);
            } else if (t.getDueTime() == null && today.equals(t.getDueDate())) {
                n = new Notification("Due today", "\"" + t.getTitle() + "\" is due today", Notification.Level.INFO);
            }
            if (n != null) {
                alreadyNotified.add(key);
                queue.put(n);                           // may block when the queue is full
            }
        }
    }

    // ------------------------------------------------------------------ thread control

    /** Waits (without using CPU) while the thread is suspended. */
    private void waitIfSuspended() throws InterruptedException {
        synchronized (pauseLock) {
            while (suspended && running) {
                pauseLock.wait();
            }
        }
    }

    public void suspendReminders() {
        synchronized (pauseLock) {
            suspended = true;
        }
    }

    public void resumeReminders() {
        synchronized (pauseLock) {
            suspended = false;
            pauseLock.notifyAll();
        }
    }

    public void stopReminders() {
        running = false;
        resumeReminders();      // wake up if suspended
        interrupt();            // wake up if sleeping
    }

    public boolean isSuspended() {
        synchronized (pauseLock) {
            return suspended;
        }
    }

    public void setLeadMinutes(int leadMinutes) {
        this.leadMinutes = leadMinutes;
    }

    public int getLeadMinutes() { return leadMinutes; }

    public int getScans() { return scans; }

    /** Allows the UI to repeat reminders after the user changes the lead time. */
    public void forgetNotified() {
        alreadyNotified.clear();
    }
}

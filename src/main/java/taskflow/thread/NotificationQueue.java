package taskflow.thread;

import java.util.LinkedList;

/**
 * Bounded buffer for the producer / consumer problem (Module V - inter-thread communication).
 * The ReminderThread (producer) calls put(); the NotificationDispatcher (consumer) calls take().
 * wait() and notifyAll() make the threads cooperate without busy waiting.
 */
public class NotificationQueue {

    private final LinkedList<Notification> buffer = new LinkedList<>();
    private final int capacity;

    public NotificationQueue(int capacity) {
        this.capacity = capacity;
    }

    /** Blocks while the queue is full. */
    public synchronized void put(Notification n) throws InterruptedException {
        while (buffer.size() >= capacity) {
            wait();                      // releases the lock until a consumer calls notifyAll()
        }
        buffer.addLast(n);
        notifyAll();                     // wake up a waiting consumer
    }

    /** Blocks while the queue is empty. */
    public synchronized Notification take() throws InterruptedException {
        while (buffer.isEmpty()) {
            wait();
        }
        Notification n = buffer.removeFirst();
        notifyAll();                     // wake up a waiting producer
        return n;
    }

    public synchronized int size() {
        return buffer.size();
    }
}

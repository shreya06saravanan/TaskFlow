package taskflow.thread;

import javafx.application.Platform;

import java.util.function.Consumer;

/**
 * Consumer thread: waits on the queue and hands every notification to the JavaFX Application
 * Thread with Platform.runLater (JavaFX controls may only be touched from that thread).
 */
public class NotificationDispatcher extends Thread {

    private final NotificationQueue queue;
    private final Consumer<Notification> handler;
    private volatile boolean running = true;

    public NotificationDispatcher(NotificationQueue queue, Consumer<Notification> handler) {
        super("Notification-Dispatcher");
        this.queue = queue;
        this.handler = handler;
        setDaemon(true);
        setPriority(Thread.NORM_PRIORITY + 2);   // UI feedback should be quick
    }

    @Override
    public void run() {
        while (running) {
            try {
                Notification n = queue.take();                    // blocks until something arrives
                Platform.runLater(() -> handler.accept(n));
            } catch (InterruptedException e) {
                if (!running) {
                    break;
                }
            }
        }
    }

    public void shutdown() {
        running = false;
        interrupt();
    }
}

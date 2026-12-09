package taskflow.thread;

import javafx.application.Platform;

import java.time.LocalDateTime;
import java.util.function.Consumer;

/** Ticks once a second and passes the current time to the UI (status-bar clock, thread monitor). */
public class ClockThread extends Thread {

    private final Consumer<LocalDateTime> onTick;
    private volatile boolean running = true;

    public ClockThread(Consumer<LocalDateTime> onTick) {
        super("Clock-Thread");
        this.onTick = onTick;
        setDaemon(true);
    }

    @Override
    public void run() {
        while (running) {
            LocalDateTime now = LocalDateTime.now();
            Platform.runLater(() -> onTick.accept(now));
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                running = false;
            }
        }
    }

    public void shutdown() {
        running = false;
        interrupt();
    }
}

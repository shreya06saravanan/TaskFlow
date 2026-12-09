package taskflow.thread;

import taskflow.service.CsvService;
import taskflow.service.TaskManager;

import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import java.util.function.Consumer;

/**
 * Created by IMPLEMENTING Runnable (the second way to create a thread).
 * Writes a CSV safety copy of all tasks every interval, at the LOWEST priority because
 * it must never slow down the interface.
 */
public class AutoBackupWorker implements Runnable {

    private final TaskManager manager;
    private final File target;
    private final long intervalMillis;
    private final Consumer<String> onDone;
    private volatile boolean running = true;
    private volatile int backups = 0;

    public AutoBackupWorker(TaskManager manager, File target, long intervalMillis, Consumer<String> onDone) {
        this.manager = manager;
        this.target = target;
        this.intervalMillis = intervalMillis;
        this.onDone = onDone;
    }

    /** Factory helper that wraps the Runnable into a configured Thread. */
    public Thread start() {
        Thread t = new Thread(this, "AutoBackup-Thread");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
        return t;
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(intervalMillis);
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                CsvService.exportCsv(target, manager.getAll());
                backups++;
                onDone.accept("Auto-backup saved at " + LocalTime.now().withNano(0));
            } catch (InterruptedException e) {
                running = false;
            } catch (IOException e) {
                onDone.accept("Auto-backup failed: " + e.getMessage());
            }
        }
    }

    public void stop() {
        running = false;
    }

    public int getBackups() { return backups; }
}

package taskflow.thread;

import java.util.function.IntConsumer;

/**
 * Countdown timer that runs on its own thread (implements Runnable).
 * pause() / resume() use wait() and notifyAll(); cancel() uses a volatile flag + interrupt().
 */
public class PomodoroTimer implements Runnable {

    /** Enumeration of the two phases of a Pomodoro cycle. */
    public enum Phase {
        FOCUS("Focus"), BREAK("Break");

        private final String label;

        Phase(String label) { this.label = label; }

        public String getLabel() { return label; }
    }

    private final Phase phase;
    private final int totalSeconds;
    private final IntConsumer onTick;       // receives remaining seconds
    private final Runnable onFinish;
    private final Object lock = new Object();

    private volatile boolean cancelled = false;
    private boolean paused = false;         // guarded by lock
    private volatile int remaining;

    public PomodoroTimer(Phase phase, int totalSeconds, IntConsumer onTick, Runnable onFinish) {
        this.phase = phase;
        this.totalSeconds = totalSeconds;
        this.remaining = totalSeconds;
        this.onTick = onTick;
        this.onFinish = onFinish;
    }

    @Override
    public void run() {
        onTick.accept(remaining);
        while (remaining > 0 && !cancelled) {
            try {
                synchronized (lock) {
                    while (paused && !cancelled) {
                        lock.wait();                 // sleep until resume() is called
                    }
                }
                if (cancelled) {
                    break;
                }
                Thread.sleep(1000);
                synchronized (lock) {
                    if (paused) {
                        continue;                    // paused during the sleep: do not count this second
                    }
                }
                remaining--;
                onTick.accept(remaining);
            } catch (InterruptedException e) {
                cancelled = true;
            }
        }
        if (!cancelled) {
            onFinish.run();
        }
    }

    public void pause() {
        synchronized (lock) {
            paused = true;
        }
    }

    public void resume() {
        synchronized (lock) {
            paused = false;
            lock.notifyAll();
        }
    }

    public boolean isPaused() {
        synchronized (lock) {
            return paused;
        }
    }

    /** Stops the countdown. */
    public void cancel() {
        cancelled = true;
        resume();
    }

    public Phase getPhase() { return phase; }
    public int getTotalSeconds() { return totalSeconds; }
    public int getRemaining() { return remaining; }
    public int elapsedSeconds() { return totalSeconds - remaining; }
}

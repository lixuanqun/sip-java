package com.sip.transaction;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Lightweight timer wheel abstraction.
 *
 * <p>RFC 3261 needs 11 timers per transaction. We default to a single
 * scheduled-executor backed implementation rather than a hand-rolled
 * hashed wheel because:</p>
 * <ul>
 *   <li>SIP transaction counts even on busy servers stay in the tens of
 *       thousands, well within {@link ScheduledThreadPoolExecutor} territory.</li>
 *   <li>Virtual threads carry the timer callbacks; we never need a busy
 *       loop or batch fire.</li>
 *   <li>The {@link TimerScheduler} contract is small, so a hashed-wheel
 *       implementation can be dropped in later without changing call sites.</li>
 * </ul>
 */
public interface TimerScheduler extends AutoCloseable {

    /** Schedules {@code task} to run after {@code delayMs} milliseconds. */
    Handle schedule(Runnable task, long delayMs);

    @Override
    void close();

    /** A scheduled task. Cancel it to prevent firing. Idempotent. */
    interface Handle {
        void cancel();
        boolean isCancelled();
    }

    /** Default impl backed by a 1-thread scheduled executor + virtual dispatch. */
    static TimerScheduler create() {
        return new DefaultTimerScheduler();
    }

    final class DefaultTimerScheduler implements TimerScheduler {

        private final ScheduledExecutorService scheduler;
        private final java.util.concurrent.ExecutorService dispatch;

        DefaultTimerScheduler() {
            ThreadFactory platform = r -> {
                Thread t = new Thread(r, "sip-timer-wheel");
                t.setDaemon(true);
                return t;
            };
            this.scheduler = Executors.newSingleThreadScheduledExecutor(platform);
            this.dispatch = Executors.newThreadPerTaskExecutor(
                    Thread.ofVirtual().name("sip-timer-cb-", 0).factory());
        }

        @Override
        public Handle schedule(Runnable task, long delayMs) {
            ScheduledFuture<?> f = scheduler.schedule(
                    () -> dispatch.submit(task), delayMs, TimeUnit.MILLISECONDS);
            return new HandleImpl(f);
        }

        @Override
        public void close() {
            scheduler.shutdownNow();
            dispatch.shutdownNow();
        }

        private static final class HandleImpl implements Handle {
            private final ScheduledFuture<?> future;

            HandleImpl(ScheduledFuture<?> f) {
                this.future = f;
            }

            @Override
            public void cancel() {
                future.cancel(false);
            }

            @Override
            public boolean isCancelled() {
                return future.isCancelled();
            }
        }
    }
}

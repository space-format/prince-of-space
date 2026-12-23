package io.princeofspace.intellij;

import com.intellij.openapi.util.NotNullLazyKey;
import com.intellij.openapi.util.UserDataHolder;
import com.intellij.util.concurrency.AppExecutorUtil;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

final class PrinceFormattingWork {
    private static final long CANCEL_POLL_MILLIS = 25;
    private static final long CANCEL_POLL_NANOS = TimeUnit.MILLISECONDS.toNanos(CANCEL_POLL_MILLIS);

    private static final NotNullLazyKey<PrinceFormattingWork, UserDataHolder> WORK = NotNullLazyKey.createLazyKey(
            "prince.formatting.work", ignored -> new PrinceFormattingWork(AppExecutorUtil.getAppExecutorService()));

    static PrinceFormattingWork forProject(UserDataHolder project) {
        return WORK.getValue(project);
    }

    private final Executor executor;
    private final AtomicReference<@Nullable Object> occupied = new AtomicReference<>();

    PrinceFormattingWork(Executor executor) {
        this.executor = executor;
    }

    @Nullable FutureTask<String> trySubmit(Callable<String> format) {
        Object token = new Object();
        if (!occupied.compareAndSet(null, token)) {
            return null;
        }
        var task = new FutureTask<>(() -> {
            try {
                return format.call();
            } finally {
                // A cancelled future can be done while the parser is still running.
                occupied.compareAndSet(token, null);
            }
        });
        try {
            executor.execute(() -> {
                try {
                    task.run();
                } finally {
                    // Cancellation before the task starts prevents its callable from running.
                    occupied.compareAndSet(token, null);
                }
            });
        } catch (RejectedExecutionException ex) {
            occupied.compareAndSet(token, null);
            throw ex;
        }
        return task;
    }

    static String await(FutureTask<String> task, Runnable checkCanceled, @Nullable Duration timeout)
            throws InterruptedException, TimeoutException {
        long deadline = timeout == null ? 0 : System.nanoTime() + timeout.toNanos();
        for (;;) {
            checkCanceled.run();
            long remaining = timeout == null ? CANCEL_POLL_NANOS : deadline - System.nanoTime();
            if (remaining <= 0) {
                throw new TimeoutException();
            }
            try {
                String text = task.get(Math.min(remaining, CANCEL_POLL_NANOS), TimeUnit.NANOSECONDS);
                checkCanceled.run();
                if (timeout != null && deadline - System.nanoTime() <= 0) {
                    throw new TimeoutException();
                }
                return text;
            } catch (TimeoutException ex) {
                if (timeout != null && deadline - System.nanoTime() <= 0) {
                    throw ex;
                }
            } catch (ExecutionException ex) {
                Throwable cause = ex.getCause();
                if (cause instanceof RuntimeException runtime) {
                    throw runtime;
                }
                if (cause instanceof Error error) {
                    throw error;
                }
                throw new IllegalStateException(cause);
            }
        }
    }
}

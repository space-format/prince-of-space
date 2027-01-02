package io.princeofspace.intellij;

import com.intellij.openapi.progress.ProcessCanceledException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(value = 15, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
final class PrinceFormattingWorkTest {

    @Test
    void separateWorkersDoNotBlockEachOther() throws Exception {
        var firstScheduled = new LinkedBlockingQueue<Runnable>();
        var firstWorker = new PrinceFormattingWork(firstScheduled::add);
        var secondScheduled = new LinkedBlockingQueue<Runnable>();
        var secondWorker = new PrinceFormattingWork(secondScheduled::add);

        var held = firstWorker.trySubmit(() -> "first");
        assertThat(held).isNotNull();
        assertThat(firstWorker.trySubmit(() -> "blocked")).isNull();

        var other = secondWorker.trySubmit(() -> "second");
        assertThat(other).isNotNull();
        secondScheduled.remove().run();
        assertThat(PrinceFormattingWork.await(other, () -> {}, Duration.ofSeconds(1))).isEqualTo("second");

        firstScheduled.remove().run();
        assertThat(PrinceFormattingWork.await(held, () -> {}, Duration.ofSeconds(1))).isEqualTo("first");
    }

    @Test
    void timeoutAndCancellationDoNotWaitForAnInterruptIgnoringFormatter() throws Exception {
        var scheduled = new LinkedBlockingQueue<Runnable>();
        var worker = new PrinceFormattingWork(scheduled::add);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var finished = new AtomicBoolean();
        var job = worker.trySubmit(() -> {
            entered.countDown();
            for (;;) {
                try {
                    release.await();
                    break;
                } catch (InterruptedException ignored) {
                    // The parser does not have to observe interruption.
                }
            }
            finished.set(true);
            return "late output";
        });
        var task = scheduled.remove();
        var thread = new Thread(task, "stalled test formatter");
        thread.setDaemon(true);
        thread.start();
        try {
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> PrinceFormattingWork.await(job, () -> {}, Duration.ofMillis(25)))
                    .isInstanceOf(TimeoutException.class);
            assertThatThrownBy(() -> PrinceFormattingWork.await(job, () -> {
                throw new ProcessCanceledException();
            }, Duration.ofSeconds(5))).isInstanceOf(ProcessCanceledException.class);
            job.cancel(true);
            assertThat(finished).isFalse();
            assertThat(worker.trySubmit(() -> "not queued")).isNull();
            assertThat(scheduled).isEmpty();
        } finally {
            release.countDown();
            thread.join(5000);
        }
        assertThat(finished).isTrue();
        assertThat(job.isCancelled()).isTrue();

        var next = worker.trySubmit(() -> "fresh output");
        scheduled.remove().run();
        assertThat(PrinceFormattingWork.await(next, () -> {}, Duration.ofSeconds(1))).isEqualTo("fresh output");
    }

    @Test
    void discardsAResultIfTheSaveBudgetExpiresBeforeItCanBeUsed() {
        var worker = new PrinceFormattingWork(Runnable::run);
        var job = worker.trySubmit(() -> "completed output");
        var firstCheckComplete = new AtomicBoolean();
        Duration budget = Duration.ofMillis(100);
        assertThatThrownBy(() -> PrinceFormattingWork.await(job, () -> {
            if (firstCheckComplete.getAndSet(true)) {
                long releaseAt = System.nanoTime() + budget.toNanos();
                long delay = releaseAt - System.nanoTime();
                while (delay > 0) {
                    LockSupport.parkNanos(delay);
                    delay = releaseAt - System.nanoTime();
                }
            }
        }, budget)).isInstanceOf(TimeoutException.class);
    }

    @Test
    void cancellationStillWinsOverACompletedResult() {
        var worker = new PrinceFormattingWork(Runnable::run);
        var job = worker.trySubmit(() -> "completed output");
        assertThatThrownBy(() -> PrinceFormattingWork.await(job, () -> {
            throw new ProcessCanceledException();
        }, Duration.ofSeconds(1))).isInstanceOf(ProcessCanceledException.class);
    }
}

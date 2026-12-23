package io.princeofspace.intellij;

import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.util.UserDataHolderBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.awt.event.InvocationEvent;
import java.lang.ref.WeakReference;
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
    void saveAllSharesOneDeadlineAndTheNextEventStartsFresh() {
        var event = new InvocationEvent(this, () -> {});
        var batch = new PrinceOfSpaceFormatOnSaveListener.SaveBatch(new WeakReference<>(event), 0);

        assertThat(batch.remaining(event, TimeUnit.MILLISECONDS.toNanos(900))).isEqualTo(Duration.ofMillis(100));
        assertThat(batch.remaining(event, TimeUnit.SECONDS.toNanos(1))).isEqualTo(Duration.ZERO);
        var next = new InvocationEvent(this, () -> {});
        assertThat(batch.remaining(next, TimeUnit.SECONDS.toNanos(2))).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void manualAndSaveRequestsShareOnlyTheirOwnProjectWorker() {
        var project = new UserDataHolderBase();
        var worker = PrinceFormattingWork.forProject(project);

        assertThat(PrinceFormattingWork.forProject(project)).isSameAs(worker);
        assertThat(PrinceFormattingWork.forProject(new UserDataHolderBase())).isNotSameAs(worker);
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

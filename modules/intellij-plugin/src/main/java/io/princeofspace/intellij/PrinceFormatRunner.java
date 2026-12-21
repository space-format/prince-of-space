package io.princeofspace.intellij;

import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiJavaFile;
import com.intellij.util.concurrency.AppExecutorUtil;
import io.princeofspace.Formatter;
import io.princeofspace.FormatterException;
import io.princeofspace.model.FormatterConfig;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Shared formatting logic for the manual action and format-on-save. */
public final class PrinceFormatRunner {

    private static final Logger LOG = Logger.getInstance(PrinceFormatRunner.class);
    private static final Duration SAVE_TIMEOUT = Duration.ofSeconds(1);
    private static final PrinceFormattingWork WORK = new PrinceFormattingWork(AppExecutorUtil.getAppExecutorService());
    private static final AtomicBoolean MANUAL_PENDING = new AtomicBoolean();

    private PrinceFormatRunner() {}

    static void formatManually(Project project, PsiJavaFile javaFile, Document document) {
        if (project.isDisposed() || !MANUAL_PENDING.compareAndSet(false, true)) {
            return;
        }
        boolean queued = false;
        try {
            Snapshot snapshot = snapshot(project, javaFile, document);
            var job = WORK.trySubmit(snapshot::format);
            if (job == null) {
                LOG.warn("Prince of Space skipped manual formatting for " + snapshot.path() + ": formatter busy");
                return;
            }
            try {
                new ManualTask(project, document, snapshot, job).queue();
                queued = true;
            } finally {
                if (!queued) {
                    job.cancel(true);
                }
            }
        } finally {
            if (!queued) {
                MANUAL_PENDING.set(false);
            }
        }
    }

    static void formatOnSave(Project project, PsiJavaFile javaFile, Document document) {
        ProgressManager.checkCanceled();
        Snapshot snapshot = snapshot(project, javaFile, document);
        var job = WORK.trySubmit(snapshot::format);
        if (job == null) {
            logSaveSkip(snapshot, "formatter busy");
            return;
        }
        try {
            String formatted = PrinceFormattingWork.await(job, ProgressManager::checkCanceled, SAVE_TIMEOUT);
            apply(project, document, snapshot, formatted, () -> {
                ProgressManager.checkCanceled();
                return !project.isDisposed();
            }, false);
        } catch (TimeoutException ex) {
            logSaveSkip(snapshot, "formatter timed out");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            logSaveSkip(snapshot, "interrupted");
        } catch (FormatterException ex) {
            LOG.warn("Prince of Space format on save failed: " + ex.getMessage());
        } finally {
            job.cancel(true);
        }
    }

    private static void logSaveSkip(Snapshot snapshot, String reason) {
        LOG.warn("Prince of Space skipped formatting on save for " + snapshot.path() + ": " + reason);
    }

    private static Snapshot snapshot(Project project, PsiJavaFile javaFile, Document document) {
        // Settings only need the file's language level. IntelliJ forbids PSI commits inside save listeners.
        String text = document.getText();
        long stamp = document.getModificationStamp();
        FormatterConfig config = PrinceOfSpaceProjectSettings.getInstance(project).toFormatterConfig(javaFile);
        VirtualFile vf = javaFile.getVirtualFile();
        Path nioPath = vf == null ? null : javaNioPath(vf);
        return new Snapshot(text, stamp, config, diagnosticPathFor(javaFile, vf, nioPath));
    }

    private static void apply(Project project, Document document, Snapshot snapshot, String formatted,
            BooleanSupplier mayApply, boolean unblockDocument) {
        if (snapshot.text().equals(formatted) || !mayApply.getAsBoolean() || !snapshot.isCurrent(document)) {
            return;
        }
        WriteCommandAction.runWriteCommandAction(project, "Prince of Space Format", "PrinceOfSpace", () -> {
            if (unblockDocument && mayApply.getAsBoolean() && snapshot.isCurrent(document)) {
                PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(document);
            }
            snapshot.replaceIfCurrent(document, formatted, mayApply);
        });
    }

    record Snapshot(String text, long stamp, FormatterConfig config, Path path) {
        String format() {
            return new Formatter(config).format(text, path);
        }

        boolean isCurrent(Document document) {
            return document.getModificationStamp() == stamp;
        }

        void replaceIfCurrent(Document document, String formatted, BooleanSupplier mayApply) {
            if (isCurrent(document) && mayApply.getAsBoolean()) {
                document.setText(formatted);
            }
        }
    }

    private static final class ManualTask extends Task.Backgroundable {
        private final Project project;
        private final Document document;
        private final Snapshot snapshot;
        private final FutureTask<String> job;
        private @Nullable ProgressIndicator indicator;
        private @Nullable String result;

        ManualTask(Project project, Document document, Snapshot snapshot, FutureTask<String> job) {
            super(project, "Formatting with Prince of Space", true);
            this.project = project;
            this.document = document;
            this.snapshot = snapshot;
            this.job = job;
        }

        @Override
        public void run(ProgressIndicator progress) {
            indicator = progress;
            try {
                result = PrinceFormattingWork.await(job, progress::checkCanceled, null);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ProcessCanceledException(ex);
            } catch (TimeoutException ex) {
                throw new IllegalStateException(ex);
            } finally {
                job.cancel(true);
            }
        }

        @Override
        public void onSuccess() {
            String formatted = result;
            if (formatted != null) {
                apply(project, document, snapshot, formatted, this::mayApply, true);
            }
        }

        @Override
        public void onThrowable(Throwable error) {
            if (error instanceof FormatterException) {
                if (mayApply() && snapshot.isCurrent(document)) {
                    Messages.showErrorDialog(project, error.getMessage(), "Prince of Space");
                }
            } else {
                super.onThrowable(error);
            }
        }

        @Override
        public void onFinished() {
            job.cancel(true);
            MANUAL_PENDING.set(false);
        }

        private boolean mayApply() {
            ProgressIndicator progress = indicator;
            return progress != null && !progress.isCanceled() && !project.isDisposed();
        }
    }

    // Any VFS failure means "no local NIO path"; callers fall back to the presentable name.
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    static @Nullable Path javaNioPath(VirtualFile vf) {
        try {
            if (vf.getFileSystem().getProtocol().equals("file")) {
                return vf.toNioPath();
            }
        } catch (@SuppressWarnings("unused") Exception ignored) {
            // non-local or unsupported VFS
        }
        return null;
    }

    /**
     * Prefer a real NIO path for diagnostics; fall back to the virtual file's presentable name so parser warnings are not
     * logged as {@code <unknown>}.
     */
    static Path diagnosticPathFor(PsiJavaFile javaFile, @Nullable VirtualFile vf, @Nullable Path nioPath) {
        if (nioPath != null) {
            return nioPath;
        }
        if (vf != null) {
            return Path.of(vf.getPresentableName());
        }
        return Path.of(javaFile.getName());
    }
}

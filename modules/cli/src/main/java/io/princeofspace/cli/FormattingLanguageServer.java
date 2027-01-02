package io.princeofspace.cli;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeTextDocumentParams;
import org.eclipse.lsp4j.DidChangeWatchedFilesParams;
import org.eclipse.lsp4j.DidCloseTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.DidSaveTextDocumentParams;
import org.eclipse.lsp4j.DocumentFormattingParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializeResult;
import org.eclipse.lsp4j.InitializedParams;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.MessageType;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.ServerCapabilities;
import org.eclipse.lsp4j.ServerInfo;
import org.eclipse.lsp4j.SetTraceParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;
import org.eclipse.lsp4j.TextDocumentSyncKind;
import org.eclipse.lsp4j.TextEdit;
import org.eclipse.lsp4j.jsonrpc.CompletableFutures;
import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;
import org.eclipse.lsp4j.launch.LSPLauncher;
import org.eclipse.lsp4j.services.LanguageClient;
import org.eclipse.lsp4j.services.LanguageServer;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.eclipse.lsp4j.services.WorkspaceService;
import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Language server that only formats whole Java documents.
 *
 * <p>LSP4J delivers the client's messages one at a time on a single thread, and only that thread reads or changes the
 * open documents and the settings. Formatting runs on a thread of its own with the text and settings that were current
 * when the request arrived.
 */
final class FormattingLanguageServer implements LanguageServer, TextDocumentService, WorkspaceService {
    private static final String NAME = "prince-of-space";

    private final FormatterConfig defaults;
    private final Map<String, String> openDocuments = new HashMap<>();
    private final ExecutorService listener = Executors.newSingleThreadExecutor(FormattingLanguageServer::daemonThread);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(FormattingLanguageServer::daemonThread);
    /** Completes when the client asks the server to exit, or the client's process ends. */
    private final CompletableFuture<@Nullable Void> stopped = new CompletableFuture<>();

    private Formatter formatter;
    private Optional<String> settingsProblem = Optional.empty();
    private @Nullable Object initializationOptions;
    private @Nullable LanguageClient client;
    private volatile boolean shutdownRequested;

    /** @param defaults configuration for every option that the client's settings leave out */
    FormattingLanguageServer(FormatterConfig defaults) {
        this.defaults = defaults;
        this.formatter = new Formatter(defaults);
    }

    /**
     * Serves one client until it asks the server to exit, closes {@code in}, or its process ends.
     *
     * @return the exit code the protocol asks for: {@code 0} after a shutdown request, otherwise {@code 1}
     */
    int run(InputStream in, OutputStream out) throws InterruptedException, ExecutionException {
        worker.execute(() -> WarmUp.run(worker, WarmUp.ROUNDS));
        Launcher<LanguageClient> launcher =
                LSPLauncher.createServerLauncher(this, in, out, listener, messages -> messages);
        client = launcher.getRemoteProxy();
        Future<Void> listening = launcher.startListening();
        // A blocked read cannot be interrupted, so cancelling ends the wait below and not the read.
        var unused = stopped.thenRun(() -> listening.cancel(true));
        try {
            listening.get();
        } catch (CancellationException e) {
            return exitCode();
        }
        return exitCode();
    }

    /** A thread that does not keep Java running when {@link #run} or its caller ends with an error. */
    private static Thread daemonThread(Runnable task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        return thread;
    }

    private int exitCode() {
        return shutdownRequested ? 0 : 1;
    }

    @Override
    public CompletableFuture<InitializeResult> initialize(InitializeParams params) {
        Integer clientProcess = params.getProcessId();
        if (clientProcess != null) {
            // Another program can hold the input open after the client's process is gone.
            ProcessHandle.of(clientProcess)
                    .ifPresentOrElse(
                            process -> {
                                var unused = process.onExit().thenRun(() -> stopped.complete(null));
                            },
                            () -> stopped.complete(null));
        }
        initializationOptions = params.getInitializationOptions();
        applySettings(null);
        ServerCapabilities capabilities = new ServerCapabilities();
        capabilities.setTextDocumentSync(TextDocumentSyncKind.Full);
        capabilities.setDocumentFormattingProvider(true);
        String version = FormattingLanguageServer.class.getPackage().getImplementationVersion();
        return CompletableFuture.completedFuture(
                new InitializeResult(capabilities, new ServerInfo(NAME, version)));
    }

    @Override
    public void initialized(InitializedParams params) {
        showSettingsProblem();
    }

    @Override
    public void didChangeConfiguration(DidChangeConfigurationParams params) {
        Optional<String> previousProblem = settingsProblem;
        applySettings(params.getSettings());
        if (!settingsProblem.equals(previousProblem)) {
            showSettingsProblem();
        }
    }

    private void applySettings(@Nullable Object settings) {
        try {
            formatter = new Formatter(LanguageServerSettings.read(defaults, initializationOptions, settings));
            settingsProblem = Optional.empty();
        } catch (IllegalArgumentException e) {
            settingsProblem = Optional.of(
                    "Prince of Space does not format until its settings are fixed: " + e.getMessage());
        }
    }

    private void showSettingsProblem() {
        if (client != null && settingsProblem.isPresent()) {
            client.showMessage(new MessageParams(MessageType.Error, settingsProblem.get()));
        }
    }

    @Override
    public void didOpen(DidOpenTextDocumentParams params) {
        openDocuments.put(params.getTextDocument().getUri(), params.getTextDocument().getText());
    }

    @Override
    public void didChange(DidChangeTextDocumentParams params) {
        for (TextDocumentContentChangeEvent change : params.getContentChanges()) {
            openDocuments.put(params.getTextDocument().getUri(), change.getText());
        }
    }

    @Override
    public void didClose(DidCloseTextDocumentParams params) {
        openDocuments.remove(params.getTextDocument().getUri());
    }

    @Override
    public CompletableFuture<List<? extends TextEdit>> formatting(DocumentFormattingParams params) {
        String source = openDocuments.get(params.getTextDocument().getUri());
        if (source == null) {
            return CompletableFuture.failedFuture(
                    requestFailed("The editor did not open " + params.getTextDocument().getUri()));
        }
        if (settingsProblem.isPresent()) {
            return CompletableFuture.failedFuture(requestFailed(settingsProblem.get()));
        }
        Formatter current = formatter;
        return CompletableFutures.computeAsync(
                worker,
                cancelled -> {
                    cancelled.checkCanceled();
                    return format(current, source);
                });
    }

    private static List<TextEdit> format(Formatter formatter, String source) {
        FormatResult result;
        try {
            result = formatter.formatResult(source);
        } catch (StackOverflowError e) {
            throw requestFailed("Cannot format: the code is nested too deeply");
        }
        if (result instanceof FormatResult.Success success) {
            String formatted = success.formattedSource();
            return formatted.equals(source) ? List.of() : List.of(new TextEdit(wholeDocument(source), formatted));
        }
        throw requestFailed("Cannot format: " + FailureLine.of((FormatResult.Failure) result, source));
    }

    /**
     * Returns the range up to the start of the line after the last one. Neovim keeps an empty line after the new text
     * when the range ends within a last line that has no newline.
     */
    private static Range wholeDocument(String source) {
        Position end = endOf(source);
        return new Range(new Position(0, 0), end.getCharacter() == 0 ? end : new Position(end.getLine() + 1, 0));
    }

    /** Returns the protocol position after the last character of {@code text}; lines and characters count from 0. */
    static Position endOf(String text) {
        String[] lines = text.split("\r\n|\n|\r", -1);
        return new Position(lines.length - 1, lines[lines.length - 1].length());
    }

    private static ResponseErrorException requestFailed(String message) {
        return new ResponseErrorException(new ResponseError(ResponseErrorCode.RequestFailed, message, null));
    }

    @Override
    public CompletableFuture<Object> shutdown() {
        shutdownRequested = true;
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void exit() {
        stopped.complete(null);
    }

    @Override
    public TextDocumentService getTextDocumentService() {
        return this;
    }

    @Override
    public WorkspaceService getWorkspaceService() {
        return this;
    }

    @Override
    public void didSave(DidSaveTextDocumentParams params) {
        // Formatting uses the text of the open document, not the file.
    }

    @Override
    public void didChangeWatchedFiles(DidChangeWatchedFilesParams params) {
        // Formatting uses the text of the open document, not the file.
    }

    @Override
    public void setTrace(SetTraceParams params) {
        // Some clients always send this; there is nothing to trace.
    }
}

package io.princeofspace.cli;

import com.google.gson.JsonParser;
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.DocumentFormattingParams;
import org.eclipse.lsp4j.FormattingOptions;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializedParams;
import org.eclipse.lsp4j.MessageActionItem;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.ShowMessageRequestParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.TextEdit;
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;
import org.eclipse.lsp4j.launch.LSPLauncher;
import org.eclipse.lsp4j.services.LanguageClient;
import org.eclipse.lsp4j.services.LanguageServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

/** Speaks the language server protocol with the packaged JAR, as an editor does. */
@Timeout(60)
class LanguageServerJarTest {
    private static final String URI = "file:///T.java";
    private static final String SOURCE = "class T { void m() { call(first, second); } }";
    private static final Path JAR = Path.of(System.getProperty("cli.jar.path"));

    private final BlockingQueue<String> shownMessages = new LinkedBlockingQueue<>();
    private Process process;
    private LanguageServer server;

    @BeforeEach
    void startServer() throws IOException {
        startServer(JAR);
    }

    private void startServer(Path jar) throws IOException {
        process = start(jar, "--language-server", "--indent-size", "3");
        var launcher = LSPLauncher.createClientLauncher(new Client(), process.getInputStream(), process.getOutputStream());
        var unused = launcher.startListening();
        server = launcher.getRemoteProxy();
    }

    @AfterEach
    void stopServer() {
        process.destroyForcibly();
    }

    @Test
    void formatsWithTheCommandLineOptionsAndTheSettingsInForce() {
        initialize("{\"lineLength\": 20}", null);
        open(SOURCE);
        String formatted = format();
        assertThat(formatted).isEqualTo(formatter(FormatterConfig.builder().indentSize(3).lineLength(20)).format(SOURCE));

        change(formatted);
        assertThat(edits()).as("formatting again changes nothing").isEmpty();

        changeSettings("{\"indentSize\": 2}");
        assertThat(format()).isEqualTo(formatter(FormatterConfig.builder().indentSize(2)).format(SOURCE));
    }

    /** An edit that ends inside a last line without a newline makes Neovim keep an empty line after the new text. */
    @Test
    void theEditEndsAfterTheLastLineWhetherOrNotTheFileEndsWithANewline() {
        initialize(null, null);
        for (String source : List.of("class T{\n}", "class T{\n}\n")) {
            open(source);
            assertThat(edits()).singleElement().satisfies(edit -> {
                assertThat(edit.getRange()).isEqualTo(new Range(new Position(0, 0), new Position(2, 0)));
                assertThat(edit.getNewText()).isEqualTo("class T {\n}\n");
            });
        }
    }

    @Test
    void reportsASyntaxErrorInsteadOfAnEdit() {
        initialize(null, null);
        open("class T {\r\n  int x = ;\r\n}\r\n");

        assertThat(server.getTextDocumentService().formatting(request()))
                .failsWithin(30, SECONDS)
                .withThrowableThat()
                .withMessageEndingWith("Cannot format: line 2, column 9: Parse error. Found \";\"");
    }

    @Test
    void reportsCodeNestedTooDeeplyInOneLineAndKeepsFormatting() {
        initialize(null, null);
        open("class T { int x = " + "(".repeat(10_000) + "1" + ")".repeat(10_000) + "; }");

        assertThat(server.getTextDocumentService().formatting(request()))
                .failsWithin(30, SECONDS)
                .withThrowableThat()
                .havingCause()
                .isInstanceOfSatisfying(ResponseErrorException.class, failure -> assertThat(failure.getResponseError())
                        .isEqualTo(new ResponseError(
                                ResponseErrorCode.RequestFailed, "Cannot format: the code is nested too deeply", null)));

        open(SOURCE);
        assertThat(format()).contains("call(first, second);");
    }

    @Test
    void namesAWrongSettingAndFormatsOnlyOnceItIsFixed() throws InterruptedException {
        initialize("{\"lineLenght\": 100}", null);
        open(SOURCE);

        assertThat(shownMessages.poll(30, SECONDS)).contains("unknown option \"lineLenght\"");
        assertThat(server.getTextDocumentService().formatting(request()))
                .failsWithin(30, SECONDS)
                .withThrowableThat()
                .withMessageContaining("unknown option \"lineLenght\"");

        changeSettings("{\"lineLength\": 100}");
        assertThat(format()).contains("call(first, second);");
    }

    @Test
    void endsWithSuccessWhenTheClientAsksItToExit() throws InterruptedException {
        initialize(null, null);
        server.shutdown().join();
        server.exit();

        assertThat(process.waitFor(30, SECONDS)).isTrue();
        assertThat(process.exitValue()).isZero();
    }

    @Test
    void endsWhenTheClientClosesTheConnection() throws Exception {
        initialize(null, null);
        process.getOutputStream().close();

        assertThat(process.waitFor(30, SECONDS)).isTrue();
    }

    @Test
    void endsWhenTheClientProcessDiesWhileTheConnectionStaysOpen() throws Exception {
        Process client = start(JAR, "--stdin");
        initialize(null, (int) client.pid());
        assertThat(process.isAlive()).isTrue();

        client.destroyForcibly();

        assertThat(process.waitFor(30, SECONDS)).isTrue();
    }

    @Test
    void endsWhenTheClientProcessIsAlreadyGone() throws Exception {
        Process client = start(JAR, "--stdin");
        client.destroyForcibly().waitFor();
        InitializeParams params = new InitializeParams();
        params.setProcessId((int) client.pid());

        var unused = server.initialize(params);

        assertThat(process.waitFor(30, SECONDS)).isTrue();
    }

    /** A download to the same path writes over the JAR, and then Java cannot load the classes it has not used yet. */
    @Test
    void endsWithItsClientAfterTheJarIsWrittenOver(@TempDir Path folder) throws Exception {
        stopServer();
        Path jar = Files.copy(JAR, folder.resolve("cli.jar"));
        startServer(jar);
        Process client = start(JAR, "--stdin");
        initialize(null, (int) client.pid());
        Files.write(jar, new byte[0]);

        client.destroyForcibly();

        assertThat(process.waitFor(30, SECONDS)).isTrue();
    }

    private static Formatter formatter(FormatterConfig.Builder config) {
        return new Formatter(config.build());
    }

    private static Process start(Path jar, String... arguments) throws IOException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>(List.of(java, "-jar", jar.toString()));
        command.addAll(List.of(arguments));
        return new ProcessBuilder(command)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
    }

    private void initialize(String options, Integer clientProcess) {
        InitializeParams params = new InitializeParams();
        params.setProcessId(clientProcess);
        params.setInitializationOptions(options == null ? null : JsonParser.parseString(options));
        assertThat(server.initialize(params).join().getCapabilities().getDocumentFormattingProvider().getLeft()).isTrue();
        server.initialized(new InitializedParams());
    }

    private void changeSettings(String settings) {
        server.getWorkspaceService()
                .didChangeConfiguration(new DidChangeConfigurationParams(JsonParser.parseString(settings)));
    }

    private void open(String text) {
        server.getTextDocumentService()
                .didOpen(new DidOpenTextDocumentParams(new TextDocumentItem(URI, "java", 1, text)));
    }

    private void change(String text) {
        server.getTextDocumentService().didChange(new DidChangeTextDocumentParams(
                new VersionedTextDocumentIdentifier(URI, 2), List.of(new TextDocumentContentChangeEvent(text))));
    }

    private String format() {
        List<? extends TextEdit> edits = edits();
        assertThat(edits).hasSize(1);
        return edits.get(0).getNewText();
    }

    private List<? extends TextEdit> edits() {
        return server.getTextDocumentService().formatting(request()).join();
    }

    private static DocumentFormattingParams request() {
        return new DocumentFormattingParams(new TextDocumentIdentifier(URI), new FormattingOptions(4, true));
    }

    private final class Client implements LanguageClient {
        @Override
        public void showMessage(MessageParams message) {
            shownMessages.add(message.getMessage());
        }

        @Override
        public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams request) {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void telemetryEvent(Object event) {}

        @Override
        public void publishDiagnostics(PublishDiagnosticsParams diagnostics) {}

        @Override
        public void logMessage(MessageParams message) {}
    }
}

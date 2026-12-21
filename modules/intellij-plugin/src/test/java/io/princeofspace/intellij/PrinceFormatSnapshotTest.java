package io.princeofspace.intellij;

import com.intellij.openapi.editor.impl.DocumentImpl;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

final class PrinceFormatSnapshotTest {

    @Test
    void rejectsAResultFromAnOlderDocumentRevision() {
        var document = new DocumentImpl("newer text");
        long stamp = document.getModificationStamp();
        var snapshot = new PrinceFormatRunner.Snapshot("earlier text", stamp - 1, FormatterConfig.defaults(), Path.of("Sample.java"));

        snapshot.replaceIfCurrent(document, "formatted earlier text", () -> true);

        assertThat(document.getImmutableCharSequence()).hasToString("newer text");
        assertThat(document.getModificationStamp()).isEqualTo(stamp);
    }

    @Test
    void rejectsAResultAfterCancellationEvenWhenTheDocumentIsCurrent() {
        var document = new DocumentImpl("unformatted text");
        long stamp = document.getModificationStamp();
        var snapshot = new PrinceFormatRunner.Snapshot("unformatted text", stamp, FormatterConfig.defaults(), Path.of("Sample.java"));

        snapshot.replaceIfCurrent(document, "formatted text", () -> false);

        assertThat(document.getImmutableCharSequence()).hasToString("unformatted text");
        assertThat(document.getModificationStamp()).isEqualTo(stamp);
    }
}

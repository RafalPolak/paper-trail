package io.papertrail.documents.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Files are recognized by what is in them, not by their name. */
class FileSignatureTest {

    @Test
    void acceptsPdfAndPictures() {
        assertThat(FileSignature.isAccepted(text("%PDF-1.7 ..."))).isTrue();
        assertThat(FileSignature.isAccepted(bytes(0xFF, 0xD8, 0xFF, 0xE0))).isTrue();
        assertThat(FileSignature.isAccepted(bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "%PDF", "%PDF-", "<html>%PDF-1.7", "MZ executable"})
    void refusesEverythingElse(String content) {
        assertThat(FileSignature.isAccepted(text(content))).isFalse();
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] bytes(int... values) {
        var bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            bytes[i] = (byte) values[i];
        }
        return bytes;
    }
}

package io.papertrail.documents.domain;

import java.util.Arrays;

/** The file types we accept, recognized by their first bytes. File names and browsers can be wrong. */
public enum FileSignature {
    PDF('%', 'P', 'D', 'F', '-'),
    JPEG(0xFF, 0xD8, 0xFF),
    PNG(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);

    private final byte[] start;

    FileSignature(int... start) {
        this.start = new byte[start.length];
        for (int i = 0; i < start.length; i++) {
            this.start[i] = (byte) start[i];
        }
    }

    public static boolean isAccepted(byte[] content) {
        return Arrays.stream(values()).anyMatch(type -> type.matches(content));
    }

    private boolean matches(byte[] content) {
        return content.length > start.length && Arrays.equals(content, 0, start.length, start, 0, start.length);
    }
}

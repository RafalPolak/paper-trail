package io.papertrail.shared;

/**
 * A request that can't be fulfilled for a reason the user can understand. The message is shown to them.
 */
public final class ProblemException extends RuntimeException {

    public enum Kind {
        /** The input breaks a rule that the API contract can't express. */
        INVALID,
        /** It doesn't exist, or the caller may not know that it does. */
        NOT_FOUND,
        /** The caller knows about it, but may not do this. */
        FORBIDDEN,
        /** It was possible a moment ago, but someone or something else was faster. */
        CONFLICT
    }

    private final Kind kind;
    private final String code;

    private ProblemException(Kind kind, String code, String message) {
        super(message);
        this.kind = kind;
        this.code = code;
    }

    public static ProblemException invalid(String code, String message) {
        return new ProblemException(Kind.INVALID, code, message);
    }

    public static ProblemException notFound(String code, String message) {
        return new ProblemException(Kind.NOT_FOUND, code, message);
    }

    public static ProblemException forbidden(String code, String message) {
        return new ProblemException(Kind.FORBIDDEN, code, message);
    }

    public static ProblemException conflict(String code, String message) {
        return new ProblemException(Kind.CONFLICT, code, message);
    }

    public Kind kind() {
        return kind;
    }

    /** Stable name for the error, such as {@code TASK_ALREADY_CLAIMED}. */
    public String code() {
        return code;
    }
}

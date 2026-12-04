package pl.koziolekweb.redicer.result;

import java.util.Objects;

/** A {@link RollError} as an exception, for the failed side of a {@code Try}. */
public final class RollException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient RollError error;

    /**
     * Wraps the error; the message of the exception is the message of the error.
     *
     * @param error why the roll gave no result
     */
    public RollException(RollError error) {
        super(Objects.requireNonNull(error, "error").message());
        this.error = error;
    }

    /**
     * Returns the wrapped error.
     *
     * @return why the roll gave no result
     */
    public RollError error() {
        return error;
    }
}

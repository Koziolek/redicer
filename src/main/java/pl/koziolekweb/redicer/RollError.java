package pl.koziolekweb.redicer;

/** Reason why a roll gave no result. */
public sealed interface RollError {

    /**
     * Describes the error.
     *
     * @return a human readable message
     */
    String message();

    /** The {@link Roll} has already been rolled. */
    record AlreadyRolled() implements RollError {
        @Override
        public String message() {
            return "the roll has already been rolled";
        }
    }

    /** The result of the roll does not fit in an {@code int}. */
    record Overflow() implements RollError {
        @Override
        public String message() {
            return "the result of the roll does not fit in an int";
        }
    }
}

package pl.koziolekweb.redicer.result;

import java.util.Objects;

/** Reason why a roll gave no result. */
public sealed interface RollError {

    /**
     * Describes the error.
     *
     * @return a human readable message
     */
    String message();

    /**
     * Sums this error with another one, for example when both sides of opposite rolls failed.
     *
     * @param other the second error
     * @return an error which holds this error and the other one
     */
    default RollError and(RollError other) {
        return new Combined(this, other);
    }

    /**
     * The sum of two errors. Both are kept, so nothing is lost; a sum may be a part of another sum.
     *
     * @param first the first error
     * @param second the second error
     */
    record Combined(RollError first, RollError second) implements RollError {

        /**
         * Checks that both errors are present.
         *
         * @throws NullPointerException if an error is {@code null}
         */
        public Combined {
            Objects.requireNonNull(first, "first");
            Objects.requireNonNull(second, "second");
        }

        @Override
        public String message() {
            return first.message() + "; " + second.message();
        }
    }

    /** The {@link pl.koziolekweb.redicer.Roll} has already been rolled. */
    record AlreadyRolled() implements RollError {
        @Override
        public String message() {
            return "the roll has already been rolled";
        }
    }

    /**
     * A dice description could not be parsed.
     *
     * @param description the parsed text
     * @param position the index in the text at which the error was found
     * @param reason what is wrong
     */
    record InvalidDescription(String description, int position, String reason)
            implements RollError {

        @Override
        public String message() {
            return "invalid dice description \""
                    + description
                    + "\" at position "
                    + position
                    + ": "
                    + reason;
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

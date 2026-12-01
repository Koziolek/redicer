package pl.koziolekweb.redicer;

import java.text.ParseException;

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

    /**
     * A dice description could not be parsed.
     *
     * @param description the parsed text
     * @param position the index in the text at which the error was found
     * @param reason what is wrong
     */
    record InvalidDescription(String description, int position, String reason)
            implements RollError {

        static InvalidDescription of(String description, ParseException error) {
            return new InvalidDescription(description, error.getErrorOffset(), error.getMessage());
        }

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

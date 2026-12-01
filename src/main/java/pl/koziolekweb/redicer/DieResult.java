package pl.koziolekweb.redicer;

import java.util.Objects;

/**
 * A single rolled die.
 *
 * @param die the die which was rolled
 * @param value the value drawn for the die
 */
public record DieResult(CommonDice die, int value) {

    /** Requires the die. */
    public DieResult {
        Objects.requireNonNull(die, "die");
    }
}

package pl.koziolekweb.redicer.result;

import java.util.Objects;
import pl.koziolekweb.redicer.dice.CommonDice;

/**
 * A single rolled die.
 *
 * @param die the die which was rolled
 * @param rolled the value drawn for the die
 * @param value the value of the die after the modifiers; it is the same as {@code rolled} unless
 *     the roll has a threshold, where the modifiers change the value of every die (at least 1)
 * @param critical the critical state of the die; {@link Critical#NONE} unless the roll declared
 *     criticals
 */
public record DieResult(CommonDice die, int rolled, int value, Critical critical) {

    /** Requires the die and the critical state. */
    public DieResult {
        Objects.requireNonNull(die, "die");
        Objects.requireNonNull(critical, "critical");
    }

    /**
     * Creates the result of a die which is not critical.
     *
     * @param die the die which was rolled
     * @param rolled the value drawn for the die
     * @param value the value of the die after the modifiers
     */
    public DieResult(CommonDice die, int rolled, int value) {
        this(die, rolled, value, Critical.NONE);
    }

    /**
     * Creates the result of a die without a modifier.
     *
     * @param die the die which was rolled
     * @param value the value drawn for the die
     */
    public DieResult(CommonDice die, int value) {
        this(die, value, value);
    }
}

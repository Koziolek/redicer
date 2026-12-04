package pl.koziolekweb.redicer.dice;

import java.util.Objects;

/**
 * Exploding die: when a roll gives {@code minimum} or more, the die is rolled again and the new
 * value is a new die of the result; this repeats until a roll is lower than {@code minimum}. The
 * condition uses the drawn value, before any modifier.
 *
 * @param die the kind of the die
 * @param minimum the lowest drawn value which explodes, from 1 to the pips of the die; with 1 the
 *     die always explodes, so only the limit of explosions of a roll stops it
 */
public record ExplodingDice(CommonDice die, int minimum) implements Dice {

    /**
     * Validates the die and the minimum.
     *
     * @throws NullPointerException if {@code die} is {@code null}
     * @throws IllegalArgumentException if {@code minimum} is outside {@code 1..pips}
     */
    public ExplodingDice {
        Objects.requireNonNull(die, "die");
        if (minimum < 1 || minimum > die.pips()) {
            throw new IllegalArgumentException(
                    "minimum (" + minimum + ") must be from 1 to " + die.pips());
        }
    }
}

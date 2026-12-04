package pl.koziolekweb.redicer.result;

import java.util.Map;
import java.util.Objects;
import pl.koziolekweb.redicer.dice.CommonDice;

/**
 * Immutable result of a cascade roll: the first roll with a threshold and the second roll of the
 * dice which reached it.
 *
 * @param first the result of the first roll, with a threshold
 * @param second the result of the second roll; its dice are the successes of the first roll, in the
 *     same order
 */
public record CascadeRollResult(RollResult first, RollResult second) {

    /**
     * Checks that both results are present.
     *
     * @throws NullPointerException if a result is {@code null}
     */
    public CascadeRollResult {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
    }

    /**
     * Returns the total of the cascade roll: the sum of the dice of the second roll.
     *
     * @return the total, 0 if the first roll had no success
     */
    public int sum() {
        return second.sum();
    }

    /**
     * Returns the number of dice of the second roll by their values, see {@link
     * RollResult#countsByValue()}.
     *
     * @return the counts of the second roll
     */
    public Map<CommonDice, Map<Integer, Integer>> countsByValue() {
        return second.countsByValue();
    }
}

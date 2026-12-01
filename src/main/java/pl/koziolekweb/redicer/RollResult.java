package pl.koziolekweb.redicer;

import java.util.List;

/**
 * Immutable result of a roll.
 *
 * @param dices the rolled dice with their values, without constant modifiers
 * @param constantPart the sum of the constant modifiers
 */
public record RollResult(List<DieResult> dices, int constantPart) {

    /**
     * Copies the dice and checks that the total fits in an {@code int}.
     *
     * @throws ArithmeticException if the total does not fit in an {@code int}
     */
    public RollResult {
        dices = List.copyOf(dices);
        Math.toIntExact(total(dices, constantPart));
    }

    /**
     * Returns the total of the roll.
     *
     * @return the sum of the values of the dice and the constant part
     */
    public int get() {
        return Math.toIntExact(total(dices, constantPart));
    }

    private static long total(List<DieResult> dices, int constantPart) {
        return dices.stream().mapToLong(DieResult::value).sum() + constantPart;
    }
}

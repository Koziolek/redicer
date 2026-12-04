package pl.koziolekweb.redicer.dice;

/**
 * Common die. It has from 1 to {@code pips} pips and this is the closed range of its random values.
 *
 * @param pips the number of pips, at least 1
 */
public record CommonDice(int pips) implements Dice {

    /**
     * Validates the number of pips.
     *
     * @throws IllegalArgumentException if {@code pips} is lower than 1
     */
    public CommonDice {
        if (pips < 1) {
            throw new IllegalArgumentException("pips (" + pips + ") must be greater than 0");
        }
    }
}

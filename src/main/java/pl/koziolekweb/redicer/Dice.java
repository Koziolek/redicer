package pl.koziolekweb.redicer;

/**
 * Description of a die or of a constant modifier of a roll. It holds no random generator and does
 * not roll by itself.
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public sealed interface Dice permits CommonDice, ConstDice {

    /**
     * Returns a die with values from the closed range {@code 1..pips}.
     *
     * @param pips the number of pips, at least 1
     * @return the die
     * @throws IllegalArgumentException if {@code pips} is lower than 1
     */
    static Dice of(int pips) {
        return new CommonDice(pips);
    }

    /**
     * Returns a constant modifier of a roll.
     *
     * @param value the value to add; a negative one is subtracted
     * @return the modifier
     */
    static Dice constant(int value) {
        return new ConstDice(value);
    }
}

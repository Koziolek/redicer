package pl.koziolekweb.redicer.dice;

/**
 * Description of a die or of a constant modifier of a roll. It holds no random generator and does
 * not roll by itself.
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public sealed interface Dice permits CommonDice, ConstDice, ExplodingDice {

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
     * Returns a die which explodes on its highest value.
     *
     * @param pips the number of pips, at least 1
     * @return the exploding die
     * @throws IllegalArgumentException if {@code pips} is lower than 1
     */
    static Dice exploding(int pips) {
        return new ExplodingDice(new CommonDice(pips), pips);
    }

    /**
     * Returns a die which explodes on a drawn value of {@code minimum} or more.
     *
     * @param pips the number of pips, at least 1
     * @param minimum the lowest value which explodes, from 1 to {@code pips}
     * @return the exploding die
     * @throws IllegalArgumentException if {@code pips} is lower than 1 or {@code minimum} is
     *     outside {@code 1..pips}
     */
    static Dice exploding(int pips, int minimum) {
        return new ExplodingDice(new CommonDice(pips), minimum);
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

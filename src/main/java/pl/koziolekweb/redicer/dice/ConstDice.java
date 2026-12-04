package pl.koziolekweb.redicer.dice;

/**
 * Constant modifier of a roll.
 *
 * @param value the value added to the roll; a negative one is subtracted
 */
public record ConstDice(int value) implements Dice {}

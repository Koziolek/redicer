package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A predefined, reusable group of dice and constant modifiers, e.g. the attack of a character. It
 * is immutable: adding to a bucket gives a new one.
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public final class Bucket {

    private final List<Dice> dices;
    private final RandomProvider randomProvider;

    /** Creates an empty bucket. */
    Bucket(RandomProvider randomProvider) {
        this(List.of(), Objects.requireNonNull(randomProvider, "randomProvider"));
    }

    private Bucket(List<Dice> dices, RandomProvider randomProvider) {
        this.dices = dices;
        this.randomProvider = randomProvider;
    }

    /**
     * Adds dice of one kind.
     *
     * @param count the number of dice, at least 1
     * @param die the die to add
     * @return a bucket with the content of this one and the added dice
     * @throws IllegalArgumentException if {@code count} is lower than 1
     */
    public Bucket dice(int count, CommonDice die) {
        if (count < 1) {
            throw new IllegalArgumentException("count (" + count + ") must be greater than 0");
        }
        Objects.requireNonNull(die, "die");
        return add(Collections.nCopies(count, die));
    }

    /**
     * Adds a constant modifier.
     *
     * @param value the value to add to every roll; a negative one is subtracted
     * @return a bucket with the content of this one and the modifier
     */
    public Bucket cons(int value) {
        return add(List.of(Dice.constant(value)));
    }

    /**
     * Rolls the content of the bucket. Every call is a new roll.
     *
     * @return the result of the roll; {@link RollError.Overflow} if it does not fit in an {@code
     *     int}
     */
    public Either<RollError, RollResult> roll() {
        return new Roll(dices, randomProvider).roll();
    }

    private Bucket add(List<? extends Dice> added) {
        var content = new ArrayList<Dice>(dices);
        content.addAll(added);
        return new Bucket(List.copyOf(content), randomProvider);
    }
}

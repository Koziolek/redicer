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
 * <p>An invalid description given to {@link #dice(String)} does not throw. The bucket remembers the
 * first such error and {@link #roll()} returns it.
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public final class Bucket {

    private final List<Dice> dices;
    private final RandomProvider randomProvider;

    /** The first error of a dice description, {@code null} if there was none. */
    private final RollError failure;

    /** Creates an empty bucket. */
    Bucket(RandomProvider randomProvider) {
        this(List.of(), Objects.requireNonNull(randomProvider, "randomProvider"), null);
    }

    private Bucket(List<Dice> dices, RandomProvider randomProvider, RollError failure) {
        this.dices = dices;
        this.randomProvider = randomProvider;
        this.failure = failure;
    }

    /**
     * Adds dice and constant modifiers from a description such as {@code "2d6 + 2"}. The letter
     * {@code d} may be written as {@code k}, case does not matter. Dice cannot be subtracted and
     * one description may contain at most 1000 dice.
     *
     * @param description the description
     * @return a bucket with the content of this one and the described one; if the description is
     *     invalid, a bucket whose {@link #roll()} returns {@link RollError.InvalidDescription}
     */
    public Bucket dice(String description) {
        Objects.requireNonNull(description, "description");
        if (failure != null) {
            return this;
        }
        return DiceStringParser.parseBucket(description)
                .fold(
                        error ->
                                new Bucket(
                                        dices,
                                        randomProvider,
                                        new RollError.InvalidDescription(
                                                description,
                                                error.getErrorOffset(),
                                                error.getMessage())),
                        this::add);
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
     * @return the result of the roll; {@link RollError.InvalidDescription} if an invalid
     *     description was added, {@link RollError.Overflow} if the result does not fit in an {@code
     *     int}
     */
    public Either<RollError, RollResult> roll() {
        if (failure != null) {
            return Either.left(failure);
        }
        return new Roll(dices, randomProvider).roll();
    }

    private Bucket add(List<? extends Dice> added) {
        var content = new ArrayList<Dice>(dices);
        content.addAll(added);
        return new Bucket(List.copyOf(content), randomProvider, failure);
    }
}

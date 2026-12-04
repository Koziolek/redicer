package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import io.vavr.control.Try;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.ExplodingDice;
import pl.koziolekweb.redicer.internal.DiceStringParser;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollException;
import pl.koziolekweb.redicer.result.RollResult;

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

    /** A die with this value or more is a success, {@code null} if there is no threshold. */
    private final Integer threshold;

    /** The most explosions of one exploding die of a roll. */
    private final int maxExplosions;

    /** The declared critical hits and misses. */
    private final Criticals criticals;

    /** The inserted buckets, each independent: it keeps its own dice, modifiers and provider. */
    private final List<Bucket> nested;

    /** Creates an empty bucket with the default limit of explosions. */
    Bucket(RandomProvider randomProvider) {
        this(randomProvider, Redicer.DEFAULT_MAX_EXPLOSIONS);
    }

    /** Creates an empty bucket. */
    Bucket(RandomProvider randomProvider, int maxExplosions) {
        this(
                List.of(),
                Objects.requireNonNull(randomProvider, "randomProvider"),
                null,
                null,
                maxExplosions,
                Criticals.NONE,
                List.of());
    }

    Bucket(
            List<Dice> dices,
            RandomProvider randomProvider,
            RollError failure,
            Integer threshold,
            int maxExplosions,
            Criticals criticals,
            List<Bucket> nested) {
        this.nested = nested;
        this.criticals = criticals;
        this.maxExplosions = maxExplosions;
        this.dices = dices;
        this.randomProvider = randomProvider;
        this.failure = failure;
        this.threshold = threshold;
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
                                        DefaultRedicer.invalidDescription(description, error),
                                        threshold,
                                        maxExplosions,
                                        criticals,
                                        nested),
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
     * Adds exploding dice which explode on their highest value.
     *
     * @param count the number of dice, at least 1
     * @param die the kind of the dice
     * @return a bucket with the content of this one and the added dice
     * @throws IllegalArgumentException if {@code count} is lower than 1
     * @see ExplodingDice
     */
    public Bucket exploding(int count, CommonDice die) {
        Objects.requireNonNull(die, "die");
        return exploding(count, die, die.pips());
    }

    /**
     * Adds exploding dice which explode on a drawn value of {@code minimum} or more. In a
     * description the same is {@code "2d6!5+"}; {@code "2d6!"} explodes on the highest value.
     *
     * @param count the number of dice, at least 1
     * @param die the kind of the dice
     * @param minimum the lowest value which explodes, from 1 to the pips of the die
     * @return a bucket with the content of this one and the added dice
     * @throws IllegalArgumentException if {@code count} is lower than 1 or {@code minimum} is
     *     outside {@code 1..pips}
     * @see ExplodingDice
     */
    public Bucket exploding(int count, CommonDice die, int minimum) {
        if (count < 1) {
            throw new IllegalArgumentException("count (" + count + ") must be greater than 0");
        }
        return add(Collections.nCopies(count, new ExplodingDice(die, minimum)));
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
     * Sets the threshold of the bucket from a text such as {@code "4+"}: a die has to roll 4 or
     * more to be a success. With a threshold, the constant modifiers change the value of every die
     * (never below 1) instead of the total; see {@link RollResult#successes()}. A later call
     * replaces the threshold.
     *
     * @param description the threshold: a number greater than 0 and a plus
     * @return a bucket with the content of this one and the threshold; if the text is invalid, a
     *     bucket whose {@link #roll()} returns {@link RollError.InvalidDescription}
     */
    public Bucket threshold(String description) {
        Objects.requireNonNull(description, "description");
        if (failure != null) {
            return this;
        }
        return DiceStringParser.parseThreshold(description)
                .fold(
                        error ->
                                new Bucket(
                                        dices,
                                        randomProvider,
                                        DefaultRedicer.invalidDescription(description, error),
                                        threshold,
                                        maxExplosions,
                                        criticals,
                                        nested),
                        value ->
                                new Bucket(
                                        dices,
                                        randomProvider,
                                        failure,
                                        value,
                                        maxExplosions,
                                        criticals,
                                        nested));
    }

    /**
     * Sets the threshold of the bucket; the same as {@link #threshold(String)} with {@code "n+"}.
     *
     * @param minimum the value a die has to roll to be a success, at least 1
     * @return a bucket with the content of this one and the threshold
     * @throws IllegalArgumentException if {@code minimum} is lower than 1
     */
    public Bucket threshold(int minimum) {
        if (minimum < 1) {
            throw new IllegalArgumentException(
                    "threshold (" + minimum + ") must be greater than 0");
        }
        return new Bucket(
                dices, randomProvider, failure, minimum, maxExplosions, criticals, nested);
    }

    /**
     * Inserts a ready bucket. The outer bucket still makes one roll: it rolls its own dice, and
     * every inserted bucket is rolled in the same call. The inserted bucket is independent: it
     * keeps its own dice, modifiers, threshold, criticals and provider, and the modifiers,
     * threshold and criticals of this bucket do not touch it. The result has one part for every
     * inserted bucket, see {@link RollResult#parts()}. For example two weapons with different
     * statistics can be rolled as one unit.
     *
     * @param inner the bucket to insert
     * @return a bucket with the content of this one and the inserted bucket
     * @throws NullPointerException if {@code inner} is {@code null}
     */
    public Bucket bucket(Bucket inner) {
        Objects.requireNonNull(inner, "inner");
        var content = new ArrayList<Bucket>(nested);
        content.add(inner);
        return new Bucket(
                dices,
                randomProvider,
                failure,
                threshold,
                maxExplosions,
                criticals,
                List.copyOf(content));
    }

    /**
     * Declares critical hits and misses with the default range: a die is a critical miss when it
     * rolls 1 and a critical hit when it rolls its pips (a die with one pip has no critical hit).
     * The decision is made by the natural value ({@link
     * pl.koziolekweb.redicer.result.DieResult#rolled()}), before the modifiers. With a threshold a
     * critical hit is a success and a critical miss is a failure, whatever the value; without one
     * the criticals are only reported by the result. Explicit values set earlier stay.
     *
     * @return a bucket with the content of this one and the declaration
     * @throws IllegalArgumentException if the declared ranges overlap
     */
    public Bucket critical() {
        return withCriticals(criticals.both());
    }

    /**
     * Declares critical hits for a natural value of {@code minimum} or more. Critical misses are
     * not declared by it, see {@link #critical()} and {@link #criticalMissOn(int)}.
     *
     * @param minimum the lowest natural value of a critical hit, at least 1
     * @return a bucket with the content of this one and the declaration
     * @throws IllegalArgumentException if {@code minimum} is lower than 1 or higher than the pips
     *     of a die of the bucket, if the bucket has dice of different kinds, or if the range
     *     overlaps the critical misses
     */
    public Bucket criticalHitOn(int minimum) {
        return withCriticals(criticals.hitOn(minimum));
    }

    /**
     * Declares critical misses for a natural value of {@code maximum} or less. Critical hits are
     * not declared by it, see {@link #critical()} and {@link #criticalHitOn(int)}.
     *
     * @param maximum the highest natural value of a critical miss, at least 1
     * @return a bucket with the content of this one and the declaration
     * @throws IllegalArgumentException if {@code maximum} is lower than 1 or higher than the pips
     *     of a die of the bucket, if the bucket has dice of different kinds, or if the range
     *     overlaps the critical hits
     */
    public Bucket criticalMissOn(int maximum) {
        return withCriticals(criticals.missOn(maximum));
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
        var own =
                new Roll(
                                dices,
                                randomProvider,
                                threshold,
                                threshold != null,
                                maxExplosions,
                                criticals)
                        .roll();
        if (nested.isEmpty()) {
            return own;
        }
        return own.flatMap(this::withParts);
    }

    /** Rolls every inserted bucket, each on its own, and adds the results to the own one. */
    private Either<RollError, RollResult> withParts(RollResult own) {
        var parts = new ArrayList<RollResult>();
        for (Bucket inner : nested) {
            var part = inner.roll();
            if (part.isLeft()) {
                return Either.left(part.getLeft());
            }
            parts.add(part.get());
        }
        try {
            return Either.right(
                    new RollResult(
                            own.dices(),
                            own.constantPart(),
                            own.threshold(),
                            own.truncated(),
                            parts));
        } catch (ArithmeticException e) {
            return Either.left(new RollError.Overflow());
        }
    }

    /**
     * Turns this bucket into a cascade roll: the bucket is rolled, and every die which reached the
     * threshold is rolled again, each as a die of its own kind, in a second roll. The threshold is
     * required.
     *
     * @return the definition of the cascade roll
     * @throws IllegalStateException if the bucket has no threshold, or has inserted buckets
     */
    public Cascade cascade() {
        if (threshold == null) {
            throw new IllegalStateException("a cascade roll needs a threshold");
        }
        if (!nested.isEmpty()) {
            throw new IllegalStateException("a cascade roll does not support inserted buckets");
        }
        return new Cascade(this, randomProvider, List.of());
    }

    /**
     * Rolls this bucket against another one, for example an attack against a defence. This bucket
     * is the blue side, the other one is the red side; each side rolls once, with its own provider.
     *
     * @param other the bucket of the opponent
     * @return the results of both sides; if one side fails, its error; if both sides fail, {@link
     *     RollError.Combined} of the error of this bucket and the error of the other one
     */
    public Either<RollError, OppositeRollResult> against(Bucket other) {
        Objects.requireNonNull(other, "other");
        var blue = roll();
        var red = other.roll();
        if (blue.isLeft() && red.isLeft()) {
            return Either.left(blue.getLeft().and(red.getLeft()));
        }
        if (blue.isLeft()) {
            return Either.left(blue.getLeft());
        }
        return red.map(redResult -> new OppositeRollResult(blue.get(), redResult));
    }

    /**
     * Rolls the content of the bucket like {@link #roll()}, for a style of code with {@link Try}.
     *
     * @return the result of the roll; a failure with {@link RollException} which holds the {@link
     *     RollError} if the roll gave no result
     */
    public Try<RollResult> tryRoll() {
        return roll().fold(error -> Try.failure(new RollException(error)), Try::success);
    }

    private Bucket add(List<? extends Dice> added) {
        var content = new ArrayList<Dice>(dices);
        content.addAll(added);
        criticals.validate(content);
        return new Bucket(
                List.copyOf(content),
                randomProvider,
                failure,
                threshold,
                maxExplosions,
                criticals,
                nested);
    }

    private Bucket withCriticals(Criticals declared) {
        declared.validate(dices);
        return new Bucket(
                dices, randomProvider, failure, threshold, maxExplosions, declared, nested);
    }
}

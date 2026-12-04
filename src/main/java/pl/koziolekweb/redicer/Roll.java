package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.ConstDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.ExplodingDice;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollResult;

/**
 * A one-off "cup" of dice. Its content cannot be changed and it can be rolled only once; afterwards
 * it should be discarded. A roll of an invalid description holds no dice: every {@link #roll()}
 * returns the error.
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public final class Roll {

    private final List<Dice> dices;
    private final RandomProvider randomProvider;
    private final AtomicBoolean rolled = new AtomicBoolean();

    /** Why the dice are unknown, {@code null} for a roll which can be rolled. */
    private final RollError failure;

    /** A die with this value or more is a success, {@code null} for a roll without a threshold. */
    private final Integer threshold;

    /** The constant modifiers change the value of every die, not the total. */
    private final boolean modifyEveryDie;

    /** The most explosions of one exploding die; a longer chain is cut. */
    private final int maxExplosions;

    /** The declared critical hits and misses. */
    private final Criticals criticals;

    Roll(Collection<? extends Dice> dices, RandomProvider randomProvider) {
        this(dices, randomProvider, null);
    }

    Roll(Collection<? extends Dice> dices, RandomProvider randomProvider, Integer threshold) {
        this(dices, randomProvider, threshold, threshold != null);
    }

    /**
     * Creates a roll; with {@code modifyEveryDie} the constant modifiers change the value of every
     * die, never below 1, instead of the total.
     */
    Roll(
            Collection<? extends Dice> dices,
            RandomProvider randomProvider,
            Integer threshold,
            boolean modifyEveryDie) {
        this(dices, randomProvider, threshold, modifyEveryDie, Redicer.DEFAULT_MAX_EXPLOSIONS);
    }

    /**
     * Creates a roll in which one exploding die explodes at most {@code maxExplosions} times; see
     * {@link Redicer.Builder#maxExplosions(int)}.
     */
    Roll(
            Collection<? extends Dice> dices,
            RandomProvider randomProvider,
            Integer threshold,
            boolean modifyEveryDie,
            int maxExplosions) {
        this(dices, randomProvider, threshold, modifyEveryDie, maxExplosions, Criticals.NONE);
    }

    /** Creates a roll in which the dice are critical as declared by {@code criticals}. */
    Roll(
            Collection<? extends Dice> dices,
            RandomProvider randomProvider,
            Integer threshold,
            boolean modifyEveryDie,
            int maxExplosions,
            Criticals criticals) {
        this.criticals = Objects.requireNonNull(criticals, "criticals");
        this.maxExplosions = maxExplosions;
        this.modifyEveryDie = modifyEveryDie;
        this.dices = List.copyOf(dices);
        this.randomProvider = Objects.requireNonNull(randomProvider, "randomProvider");
        this.failure = null;
        this.threshold = threshold;
    }

    private Roll(RollError failure) {
        this.criticals = Criticals.NONE;
        this.modifyEveryDie = false;
        this.maxExplosions = 0;
        this.dices = List.of();
        this.randomProvider = null;
        this.failure = Objects.requireNonNull(failure, "failure");
        this.threshold = null;
    }

    /** Creates a roll which only reports why there are no dice to roll. */
    static Roll invalid(RollError failure) {
        return new Roll(failure);
    }

    /**
     * Rolls the dice. Only the first call rolls, also when many threads call this method.
     *
     * @return the result of the roll; {@link RollError.AlreadyRolled} for every call but the first
     *     one, {@link RollError.Overflow} if the result does not fit in an {@code int}, {@link
     *     RollError.InvalidDescription} for every call if the description was invalid
     */
    public Either<RollError, RollResult> roll() {
        if (failure != null) {
            return Either.left(failure);
        }
        if (!rolled.compareAndSet(false, true)) {
            return Either.left(new RollError.AlreadyRolled());
        }
        var results = new ArrayList<DieResult>();
        long constantPart = 0;
        var truncated = false;
        for (Dice dice : dices) {
            switch (dice) {
                case CommonDice die -> {
                    var value = randomProvider.get().nextInt(1, die.pips());
                    results.add(new DieResult(die, value));
                }
                case ExplodingDice(CommonDice die, int minimum) -> {
                    var random = randomProvider.get();
                    var value = random.nextInt(1, die.pips());
                    results.add(new DieResult(die, value));
                    var explosions = 0;
                    while (value >= minimum) {
                        if (explosions == maxExplosions) {
                            truncated = true;
                            break;
                        }
                        value = random.nextInt(1, die.pips());
                        results.add(new DieResult(die, value));
                        explosions++;
                    }
                }
                case ConstDice(int value) -> constantPart += value;
            }
        }
        if (!fitsInInt(constantPart)) {
            return Either.left(new RollError.Overflow());
        }
        List<DieResult> values = results;
        if (modifyEveryDie) {
            values = modified(results, (int) constantPart);
            if (values == null) {
                return Either.left(new RollError.Overflow());
            }
            constantPart = 0;
        }
        values = classified(values);
        long diceSum = values.stream().mapToLong(DieResult::value).sum();
        if (!fitsInInt(diceSum + constantPart)) {
            return Either.left(new RollError.Overflow());
        }
        return Either.right(
                new RollResult(
                        values, (int) constantPart, Optional.ofNullable(threshold), truncated));
    }

    /** Marks the critical dice by their natural value. */
    private List<DieResult> classified(List<DieResult> results) {
        var classified = new ArrayList<DieResult>();
        for (DieResult result : results) {
            classified.add(
                    new DieResult(
                            result.die(),
                            result.rolled(),
                            result.value(),
                            criticals.classify(result.die(), result.rolled())));
        }
        return classified;
    }

    /** Adds the modifier to the value of every die, which is at least 1; null on overflow. */
    private static ArrayList<DieResult> modified(List<DieResult> results, int modifier) {
        var modified = new ArrayList<DieResult>();
        for (DieResult result : results) {
            var value = Math.max(1L, (long) result.rolled() + modifier);
            if (!fitsInInt(value)) {
                return null;
            }
            modified.add(new DieResult(result.die(), result.rolled(), (int) value));
        }
        return modified;
    }

    private static boolean fitsInInt(long value) {
        return value == (int) value;
    }
}

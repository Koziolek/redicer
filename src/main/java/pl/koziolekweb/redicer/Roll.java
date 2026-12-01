package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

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

    Roll(Collection<? extends Dice> dices, RandomProvider randomProvider) {
        this.dices = List.copyOf(dices);
        this.randomProvider = Objects.requireNonNull(randomProvider, "randomProvider");
        this.failure = null;
    }

    private Roll(RollError failure) {
        this.dices = List.of();
        this.randomProvider = null;
        this.failure = Objects.requireNonNull(failure, "failure");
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
        long diceSum = 0;
        for (Dice dice : dices) {
            switch (dice) {
                case CommonDice die -> {
                    var value = randomProvider.get().nextInt(1, die.pips());
                    results.add(new DieResult(die, value));
                    diceSum += value;
                }
                case ConstDice modifier -> constantPart += modifier.value();
            }
        }
        if (!fitsInInt(constantPart) || !fitsInInt(diceSum + constantPart)) {
            return Either.left(new RollError.Overflow());
        }
        return Either.right(new RollResult(results, (int) constantPart));
    }

    private static boolean fitsInInt(long value) {
        return value == (int) value;
    }
}

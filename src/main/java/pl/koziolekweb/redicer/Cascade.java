package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.ArrayList;
import java.util.List;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.CascadeRollResult;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.RollError;

/**
 * Immutable, reusable definition of a cascade roll. The first roll is the roll of a {@link Bucket}
 * with a threshold. The second roll is made of the dice which reached the threshold, each rolled
 * again as a die of its own kind. The modifiers of the second roll, set with {@link #cons(int)},
 * change the value of every die of that roll (never below 1); the modifiers of the bucket do not
 * move to it.
 *
 * <p>Users get it from {@link Bucket#cascade()}.
 */
public final class Cascade {

    private final Bucket bucket;
    private final RandomProvider randomProvider;
    private final List<Dice> modifiers;

    Cascade(Bucket bucket, RandomProvider randomProvider, List<Dice> modifiers) {
        this.bucket = bucket;
        this.randomProvider = randomProvider;
        this.modifiers = modifiers;
    }

    /**
     * Adds a constant modifier to the second roll.
     *
     * @param value the value added to every die of the second roll; a negative one is subtracted
     * @return a cascade with the content of this one and the modifier
     */
    public Cascade cons(int value) {
        var content = new ArrayList<>(modifiers);
        content.add(Dice.constant(value));
        return new Cascade(bucket, randomProvider, List.copyOf(content));
    }

    /**
     * Rolls the cascade. Every call is a new roll. Without a success the second roll has no dice
     * and its result is 0.
     *
     * @return the result of both rolls; the error of the first roll, for example {@link
     *     RollError.InvalidDescription} or {@link RollError.Overflow}, or {@link
     *     RollError.Overflow} of the second roll
     */
    public Either<RollError, CascadeRollResult> roll() {
        return bucket.roll()
                .flatMap(
                        first -> {
                            var dices = new ArrayList<Dice>();
                            for (DieResult success : first.successes()) {
                                dices.add(success.die());
                            }
                            dices.addAll(modifiers);
                            return new Roll(dices, randomProvider, null, true)
                                    .roll()
                                    .map(second -> new CascadeRollResult(first, second));
                        });
    }
}

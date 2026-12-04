package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.Objects;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;

/**
 * Entry point of the library. It hands its {@link RandomProvider} to every {@link Roll} and {@link
 * Bucket}. An instance is immutable and may be shared between threads if its provider may be.
 *
 * <pre>{@code
 * Redicer redicer = Redicer.build();
 * Either<RollError, RollResult> result = redicer.roll("2d6 + 2").roll();
 * }</pre>
 *
 * <p>Created by BKuczynski on 2016-10-03.
 */
public interface Redicer {

    /** The default limit of explosions of one exploding die in a roll. */
    int DEFAULT_MAX_EXPLOSIONS = 3;

    /**
     * Builds a Redicer with the default configuration, which uses {@link
     * RandomProvider#threadLocal()}.
     *
     * @return the Redicer
     */
    static Redicer build() {
        return new Builder(RandomProvider.threadLocal()).build();
    }

    /**
     * Starts the configuration with a custom source of random numbers.
     *
     * @param randomProvider the provider used by every roll
     * @return the builder
     */
    static Builder withRandomProvider(RandomProvider randomProvider) {
        return new Builder(randomProvider);
    }

    /**
     * Prepares a one-off roll of a description such as {@code "2d6 + 2"}; see {@link
     * Bucket#dice(String)} for the syntax. A threshold may follow the description, separated by
     * whitespace: {@code "3d6 + 1 4+"}; see {@link Bucket#threshold(String)}.
     *
     * @param description the description
     * @return the roll; if the description is invalid, a roll whose {@link Roll#roll()} returns
     *     {@link RollError.InvalidDescription}
     */
    Roll roll(String description);

    /**
     * Prepares a one-off roll of a single die or constant.
     *
     * @param dice what to roll
     * @return the roll
     */
    Roll roll(Dice dice);

    /**
     * Reads the description of a single die: {@code "d6"} or {@code "1d6"}.
     *
     * @param description the description
     * @return the die, or {@link RollError.InvalidDescription} if the text does not describe
     *     exactly one die
     */
    Either<RollError, CommonDice> dice(String description);

    /**
     * Returns an empty bucket to collect dice in.
     *
     * @return the bucket
     */
    Bucket bucket();

    /**
     * Rolls two descriptions against each other, for example {@code "2d6 + 2"} against {@code
     * "d20"}; see {@link Bucket#against(Bucket)}. Each description may end with a threshold, as in
     * {@link #roll(String)}.
     *
     * @param blue the description of the first side
     * @param red the description of the second side
     * @return the results of both sides; the error of an invalid description, or {@link
     *     RollError.Combined} if both are invalid
     */
    Either<RollError, OppositeRollResult> opposite(String blue, String red);

    /**
     * Rolls two ready buckets against each other; the same as {@link Bucket#against(Bucket)} of
     * {@code blue}. Every bucket rolls with its own provider, not with the one of this Redicer.
     *
     * @param blue the bucket of the first side
     * @param red the bucket of the second side
     * @return the results of both sides; the error of an invalid bucket, or {@link
     *     RollError.Combined} if both are invalid
     */
    Either<RollError, OppositeRollResult> opposite(Bucket blue, Bucket red);

    /** Configuration of a {@link Redicer}. */
    final class Builder {

        private final RandomProvider randomProvider;
        private int maxExplosions = DEFAULT_MAX_EXPLOSIONS;

        private Builder(RandomProvider randomProvider) {
            this.randomProvider = Objects.requireNonNull(randomProvider, "randomProvider");
        }

        /**
         * Sets how many times one exploding die may explode in a roll, {@value
         * #DEFAULT_MAX_EXPLOSIONS} by default. A longer chain is cut and {@link
         * pl.koziolekweb.redicer.result.RollResult#truncated()} is true. With 0 the dice never roll
         * again; a die which would explode marks the result as truncated.
         *
         * @param maxExplosions the limit, 0 or more
         * @return this builder
         * @throws IllegalArgumentException if {@code maxExplosions} is lower than 0
         */
        public Builder maxExplosions(int maxExplosions) {
            if (maxExplosions < 0) {
                throw new IllegalArgumentException(
                        "maxExplosions (" + maxExplosions + ") must not be negative");
            }
            this.maxExplosions = maxExplosions;
            return this;
        }

        /**
         * Builds the configured Redicer.
         *
         * @return the Redicer
         */
        public Redicer build() {
            return new DefaultRedicer(randomProvider, maxExplosions);
        }
    }
}

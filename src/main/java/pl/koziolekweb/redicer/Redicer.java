package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.Objects;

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
     * Bucket#dice(String)} for the syntax.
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

    /** Configuration of a {@link Redicer}. */
    final class Builder {

        private final RandomProvider randomProvider;

        private Builder(RandomProvider randomProvider) {
            this.randomProvider = Objects.requireNonNull(randomProvider, "randomProvider");
        }

        /**
         * Builds the configured Redicer.
         *
         * @return the Redicer
         */
        public Redicer build() {
            return new DefaultRedicer(randomProvider);
        }
    }
}

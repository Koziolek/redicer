package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.text.ParseException;
import java.util.List;
import java.util.Objects;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.internal.DiceStringParser;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;

/** The implementation of {@link Redicer}. */
record DefaultRedicer(RandomProvider randomProvider, int maxExplosions) implements Redicer {

    @Override
    public Roll roll(String description) {
        return DiceStringParser.parseRoll(description)
                .fold(
                        error -> Roll.invalid(invalidDescription(description, error)),
                        parsed ->
                                new Roll(
                                        parsed.dices(),
                                        randomProvider,
                                        parsed.threshold().orElse(null),
                                        parsed.threshold().isPresent(),
                                        maxExplosions));
    }

    @Override
    public Roll roll(Dice dice) {
        return new Roll(List.of(dice), randomProvider, null, false, maxExplosions);
    }

    @Override
    public Either<RollError, CommonDice> dice(String description) {
        return DiceStringParser.parseDice(description)
                .mapLeft(error -> invalidDescription(description, error));
    }

    @Override
    public Either<RollError, OppositeRollResult> opposite(String blue, String red) {
        return bucketOf(blue).against(bucketOf(red));
    }

    @Override
    public Either<RollError, OppositeRollResult> opposite(Bucket blue, Bucket red) {
        return Objects.requireNonNull(blue, "blue").against(red);
    }

    private Bucket bucketOf(String description) {
        Objects.requireNonNull(description, "description");
        return DiceStringParser.parseRoll(description)
                .fold(
                        error ->
                                new Bucket(
                                        List.of(),
                                        randomProvider,
                                        invalidDescription(description, error),
                                        null,
                                        maxExplosions,
                                        Criticals.NONE,
                                        List.of()),
                        parsed ->
                                new Bucket(
                                        parsed.dices(),
                                        randomProvider,
                                        null,
                                        parsed.threshold().orElse(null),
                                        maxExplosions,
                                        Criticals.NONE,
                                        List.of()));
    }

    @Override
    public Bucket bucket() {
        return new Bucket(randomProvider, maxExplosions);
    }

    static RollError invalidDescription(String description, ParseException error) {
        return new RollError.InvalidDescription(
                description, error.getErrorOffset(), error.getMessage());
    }
}

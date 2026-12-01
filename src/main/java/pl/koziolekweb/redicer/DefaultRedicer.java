package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.util.List;

/** The implementation of {@link Redicer}. */
record DefaultRedicer(RandomProvider randomProvider) implements Redicer {

    @Override
    public Roll roll(String description) {
        return DiceStringParser.parseBucket(description)
                .fold(
                        error -> Roll.invalid(RollError.InvalidDescription.of(description, error)),
                        dices -> new Roll(dices, randomProvider));
    }

    @Override
    public Roll roll(Dice dice) {
        return new Roll(List.of(dice), randomProvider);
    }

    @Override
    public Either<RollError, CommonDice> dice(String description) {
        return DiceStringParser.parseDice(description)
                .mapLeft(error -> RollError.InvalidDescription.of(description, error));
    }

    @Override
    public Bucket bucket() {
        return new Bucket(randomProvider);
    }
}

package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import io.vavr.control.Either;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.Bucket;
import pl.koziolekweb.redicer.CommonDice;
import pl.koziolekweb.redicer.Dices;
import pl.koziolekweb.redicer.RandomProvider;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.Roll;
import pl.koziolekweb.redicer.RollError;
import pl.koziolekweb.redicer.RollResult;

/** The examples of README.md; keep both in sync. */
class ReadmeExamplesTest {

    @Test
    void usage() {
        Redicer redicer = Redicer.build(); // default configuration

        Either<RollError, RollResult> outcome = redicer.roll("2d6 + 2").roll();

        RollResult resultMeta = outcome.get();
        int result = resultMeta.get();
        int numberOfDices = resultMeta.dices().size();
        int constantPart = resultMeta.constantPart();

        assertThat(result).isBetween(4, 14);
        assertThat(numberOfDices).isEqualTo(2);
        assertThat(constantPart).isEqualTo(2);
    }

    @Test
    void errors() {
        Redicer redicer = Redicer.build();

        String text =
                redicer.roll("2d6 - d4")
                        .roll()
                        .fold(RollError::message, ok -> String.valueOf(ok.get()));

        assertThat(text)
                .isEqualTo(
                        "invalid dice description \"2d6 - d4\" at position 6:"
                                + " dice cannot be subtracted");
    }

    @Test
    void oneOffRoll() {
        Redicer redicer = Redicer.build();

        Roll cup = redicer.roll(Dices.D20);

        assertThat(cup.roll().isRight()).isTrue();
        assertThat(cup.roll().getLeft()).isEqualTo(new RollError.AlreadyRolled());
    }

    @Test
    void customGenerator() {
        RandomProvider alwaysMax = () -> (min, max) -> max;

        Redicer redicer = Redicer.withRandomProvider(alwaysMax).build();

        assertThat(redicer.roll("2d6 + 2").roll().get().get()).isEqualTo(14);
    }

    @Test
    void predefinedAndSingleDice() {
        Redicer redicer = Redicer.build();

        Either<RollError, CommonDice> die = redicer.dice("d6");

        assertThat(die.get()).isEqualTo(Dices.D6);
    }

    @Test
    void buckets() {
        Redicer redicer = Redicer.build();

        Bucket attack = redicer.bucket().dice(2, Dices.D6).cons(2);
        Bucket sameAttack = redicer.bucket().dice("2d6").cons(2);

        Either<RollError, RollResult> first = attack.roll();
        Either<RollError, RollResult> second = attack.roll();

        assertThat(first.get().get()).isBetween(4, 14);
        assertThat(second.get().get()).isBetween(4, 14);
        assertThat(sameAttack.roll().get().dices()).hasSize(2);
    }
}

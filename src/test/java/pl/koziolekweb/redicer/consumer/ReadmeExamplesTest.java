package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.vavr.control.Either;
import io.vavr.control.Try;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.Bucket;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.Roll;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.CascadeRollResult;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollException;
import pl.koziolekweb.redicer.result.RollResult;

/** The examples of README.md; keep both in sync. */
class ReadmeExamplesTest {

    @Test
    void usage() {
        Redicer redicer = Redicer.build(); // default configuration

        Either<RollError, RollResult> outcome = redicer.roll("2d6 + 2").roll();

        RollResult resultMeta = outcome.get();
        int result = resultMeta.sum();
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
                        .fold(RollError::message, ok -> String.valueOf(ok.sum()));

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

        assertThat(redicer.roll("2d6 + 2").roll().get().sum()).isEqualTo(14);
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

        assertThat(first.get().sum()).isBetween(4, 14);
        assertThat(second.get().sum()).isBetween(4, 14);
        assertThat(sameAttack.roll().get().dices()).hasSize(2);
    }

    @Test
    void oppositeRolls() {
        RandomProvider alwaysMax = () -> (min, max) -> max;
        Redicer redicer = Redicer.withRandomProvider(alwaysMax).build();
        Bucket attack = redicer.bucket().dice("2d6 + 2");

        Either<RollError, OppositeRollResult> fight = redicer.opposite("2d6 + 2", "d20");
        Bucket defence = redicer.bucket().dice("d20");
        Either<RollError, OppositeRollResult> sameFight = attack.against(defence);
        Either<RollError, OppositeRollResult> readyFight = redicer.opposite(attack, defence);

        OppositeRollResult.Status status = fight.get().status();
        RollResult blue = fight.get().blue();

        assertThat(status).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(blue.sum()).isEqualTo(14);
        assertThat(sameFight.get()).isEqualTo(fight.get());
        assertThat(readyFight.get()).isEqualTo(fight.get());
        assertThat(redicer.opposite("2d6 +", "d").getLeft()).isInstanceOf(RollError.Combined.class);
    }

    @Test
    void threshold() {
        var random = new SequenceRandom(1, 2);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        var bucket = redicer.bucket().dice("2d6").cons(2).threshold("4+");
        var sameBucket = redicer.bucket().dice("2d6").cons(2).threshold(4);

        RollResult result = bucket.roll().get();

        assertThat(result.successes()).hasSize(1);
        assertThat(result.failures()).hasSize(1);
        assertThat(result.threshold().get()).isEqualTo(4);
        assertThat(result.dices().get(0).rolled()).isEqualTo(1);
        assertThat(result.dices().get(0).value()).isEqualTo(3);
        assertThat(sameBucket.roll().get().threshold()).isEqualTo(result.threshold());
        assertThat(redicer.bucket().dice("2d6").threshold("4").roll().isLeft()).isTrue();
    }

    @Test
    void thresholdInDescription() {
        var random = new SequenceRandom(3, 2, 5);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        RollResult result = redicer.roll("3d6+1 4+").roll().get();

        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.sum()).isEqualTo(13);
    }

    @Test
    void cancellingRolls() {
        var random = new SequenceRandom(5, 6, 4, 4, 2, 4, 6, 5);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        var fight = redicer.opposite("5d6 4+", "3d6 4+").get();

        assertThat(fight.blue().successCount()).isEqualTo(4);
        assertThat(fight.red().successCount()).isEqualTo(3);
        assertThat(fight.status()).isEqualTo(OppositeRollResult.Status.BLUE_WINS);
        assertThat(fight.margin()).isEqualTo(1);
    }

    @Test
    void exploding() {
        var random = new SequenceRandom(6, 3, 2, 4);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        RollResult result = redicer.roll("2d6! + 1d4").roll().get();

        assertThat(result.dices()).hasSize(4);
        assertThat(result.truncated()).isFalse();
    }

    @Test
    void cascade() {
        var random = new SequenceRandom(3, 2, 5, 2, 5);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        CascadeRollResult result =
                redicer.bucket()
                        .dice("3d6")
                        .cons(1)
                        .threshold("4+")
                        .cascade()
                        .cons(-2)
                        .roll()
                        .get();

        assertThat(result.first().successCount()).isEqualTo(2);
        assertThat(result.second().dices()).hasSize(2);
        assertThat(result.sum()).isEqualTo(4);
    }

    @Test
    void countsByValue() {
        var random = new SequenceRandom(2, 4, 5, 5, 1, 6);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        RollResult result = redicer.bucket().dice("6d6").roll().get();
        Map<CommonDice, Map<Integer, Integer>> counts = result.countsByValue();

        assertThat(counts.toString())
                .isEqualTo("{CommonDice[pips=6]={1=1, 2=1, 3=0, 4=1, 5=2, 6=1}}");
    }

    @Test
    void naturalRoll() {
        var random = new SequenceRandom(1, 6);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        RollResult result = redicer.bucket().dice("2d6").cons(2).threshold("4+").roll().get();

        assertThat(result.natural().toString())
                .isEqualTo("{CommonDice[pips=6]={1=1, 2=0, 3=0, 4=0, 5=0, 6=1}}");
        assertThat(result.countsByValue().toString())
                .isEqualTo("{CommonDice[pips=6]={1=0, 2=0, 3=1, 4=0, 5=0, 6=0, 7=0, 8=1}}");
    }

    @Test
    void criticalHit() {
        var random = new SequenceRandom(20);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        RollResult result =
                redicer.bucket().dice("d20").cons(-15).threshold(10).critical().roll().get();

        assertThat(result.criticalHits()).extracting(DieResult::rolled).containsExactly(20);
        assertThat(result.dices()).extracting(DieResult::value).containsExactly(5);
        assertThat(result.successCount()).isEqualTo(1);
    }

    @Test
    void criticalRangesMustNotOverlap() {
        var bucket = Redicer.build().bucket().dice("d20");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> bucket.criticalMissOn(5).criticalHitOn(4));
    }

    @Test
    void bucketInsideBucket() {
        var random = new SequenceRandom(5, 3, 4);
        Redicer redicer = Redicer.withRandomProvider(() -> random).build();

        Bucket sword = redicer.bucket().dice("2d6").cons(2).threshold(5);
        Bucket dagger = redicer.bucket().dice("d4").critical();
        RollResult result = redicer.bucket().bucket(sword).bucket(dagger).roll().get();

        assertThat(result.parts()).hasSize(2);
        assertThat(result.sum()).isEqualTo(7 + 5 + 4);
        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.criticalHits()).hasSize(1);
    }

    @Test
    void tryRoll() {
        Redicer redicer = Redicer.build();

        String text =
                redicer.bucket()
                        .dice("2d6")
                        .tryRoll()
                        .map(RollResult::sum)
                        .map(String::valueOf)
                        .getOrElse("no result");
        Try<RollResult> failed = redicer.bucket().dice("2d6 +").tryRoll();

        assertThat(Integer.parseInt(text)).isBetween(2, 12);
        assertThat(failed.getCause())
                .isInstanceOfSatisfying(
                        RollException.class,
                        exception ->
                                assertThat(exception.error())
                                        .isInstanceOf(RollError.InvalidDescription.class));
    }

    /** Draws the given values one after another, repeating them. */
    private static final class SequenceRandom implements DiceRandom {

        private final int[] values;
        private int next;

        SequenceRandom(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int min, int max) {
            return values[next++ % values.length];
        }
    }
}

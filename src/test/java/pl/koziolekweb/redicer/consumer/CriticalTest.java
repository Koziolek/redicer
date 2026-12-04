package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.Critical;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;

/** Lives outside the library package, so it uses only the public API. */
class CriticalTest {

    @Test
    void withoutDeclarationNothingIsCritical() {
        var redicer = Redicer.withRandomProvider(sequence(1, 20)).build();

        var result = redicer.bucket().dice("2d20").threshold(10).roll().get();

        assertThat(result.criticalHits()).isEmpty();
        assertThat(result.criticalMisses()).isEmpty();
        assertThat(result.successCount()).isEqualTo(1);
    }

    @Test
    void defaultRangeIsOneAndPips() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2, 19, 20)).build();

        var result = redicer.bucket().dice("4d20").critical().roll().get();

        assertThat(result.criticalMisses()).extracting(DieResult::rolled).containsExactly(1);
        assertThat(result.criticalHits()).extracting(DieResult::rolled).containsExactly(20);
        assertThat(result.dices())
                .extracting(DieResult::critical)
                .containsExactly(Critical.MISS, Critical.NONE, Critical.NONE, Critical.HIT);
    }

    @Test
    void withoutThresholdCriticalsAreOnlyReported() {
        var redicer = Redicer.withRandomProvider(sequence(1, 20)).build();

        var result = redicer.bucket().dice("2d20").cons(3).critical().roll().get();

        assertThat(result.sum()).isEqualTo(24);
        assertThat(result.criticalHits()).hasSize(1);
        assertThat(result.criticalMisses()).hasSize(1);
    }

    @Test
    void criticalHitIsSuccessWhateverTheValue() {
        var redicer = Redicer.withRandomProvider(sequence(20)).build();

        // natural 20 - 15 = 5 does not reach 10+
        var result = redicer.bucket().dice("d20").cons(-15).threshold(10).critical().roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(5);
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failures()).isEmpty();
    }

    @Test
    void criticalMissIsFailureWhateverTheValue() {
        var redicer = Redicer.withRandomProvider(sequence(1)).build();

        // natural 1 + 15 = 16 reaches 10+
        var result = redicer.bucket().dice("d20").cons(15).threshold(10).critical().roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(16);
        assertThat(result.successCount()).isZero();
        assertThat(result.failures()).hasSize(1);
    }

    @Test
    void criticalHitOnDeclaresOnlyHits() {
        var redicer = Redicer.withRandomProvider(sequence(1, 18, 19, 20)).build();

        var result = redicer.bucket().dice("4d20").criticalHitOn(19).roll().get();

        assertThat(result.criticalHits()).extracting(DieResult::rolled).containsExactly(19, 20);
        assertThat(result.criticalMisses()).isEmpty();
    }

    @Test
    void criticalMissOnDeclaresOnlyMisses() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2, 3, 20)).build();

        var result = redicer.bucket().dice("4d20").criticalMissOn(2).roll().get();

        assertThat(result.criticalMisses()).extracting(DieResult::rolled).containsExactly(1, 2);
        assertThat(result.criticalHits()).isEmpty();
    }

    @Test
    void explicitValueKeepsTheOtherDefault() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2, 20)).build();

        var result = redicer.bucket().dice("3d20").critical().criticalMissOn(2).roll().get();

        assertThat(result.criticalMisses()).hasSize(2);
        assertThat(result.criticalHits()).hasSize(1);
    }

    @Test
    void explodingDiceCanBeCritical() {
        var redicer = Redicer.withRandomProvider(sequence(6, 1)).build();

        var result = redicer.bucket().dice("d6!").critical().roll().get();

        assertThat(result.dices()).hasSize(2);
        assertThat(result.criticalHits()).hasSize(1);
        assertThat(result.criticalMisses()).hasSize(1);
    }

    @Test
    void criticalsDecideOppositeRoll() {
        var redicer = Redicer.withRandomProvider(sequence(1, 20)).build();
        var blue = redicer.bucket().dice("d20").cons(15).threshold(10).critical();
        var red = redicer.bucket().dice("d20").cons(-15).threshold(10).critical();

        var result = blue.against(red).get();

        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(result.margin()).isEqualTo(1);
    }

    @Test
    void overlappingRangesAreRejected() {
        var bucket = Redicer.build().bucket().dice("d20");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> bucket.criticalMissOn(5).criticalHitOn(4));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> bucket.criticalHitOn(4).criticalMissOn(4));
        assertThatIllegalArgumentException().isThrownBy(() -> bucket.critical().criticalMissOn(20));
        assertThatIllegalArgumentException().isThrownBy(() -> bucket.critical().criticalHitOn(1));
    }

    @Test
    void validatesValuesAgainstTheDice() {
        var bucket = Redicer.build().bucket().dice(1, Dices.D6);

        assertThatIllegalArgumentException().isThrownBy(() -> bucket.criticalHitOn(0));
        assertThatIllegalArgumentException().isThrownBy(() -> bucket.criticalMissOn(0));
        assertThatIllegalArgumentException().isThrownBy(() -> bucket.criticalHitOn(7));
    }

    @Test
    void explicitValueNeedsOneKindOfDice() {
        var mixed = Redicer.build().bucket().dice("d20 + d6");

        assertThatIllegalArgumentException().isThrownBy(() -> mixed.criticalHitOn(5));
        assertThat(mixed.critical()).isNotNull();
    }

    @Test
    void orderOfCallsDoesNotMatter() {
        var redicer = Redicer.build();

        assertThat(redicer.bucket().criticalHitOn(5).dice("2d6")).isNotNull();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> redicer.bucket().criticalHitOn(5).dice("d6 + d8"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> redicer.bucket().criticalHitOn(7).dice("d6"));
    }

    @Test
    void dieWithOnePipHasNoDefaultHit() {
        var redicer = Redicer.withRandomProvider(sequence(1)).build();

        var result = redicer.bucket().dice(1, new CommonDice(1)).critical().roll().get();

        assertThat(result.criticalMisses()).hasSize(1);
        assertThat(result.criticalHits()).isEmpty();
    }

    private static RandomProvider sequence(int... values) {
        var next = new AtomicInteger();
        DiceRandom random = (min, max) -> values[next.getAndIncrement()];
        return () -> random;
    }
}

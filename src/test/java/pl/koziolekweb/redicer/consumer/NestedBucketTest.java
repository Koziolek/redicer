package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;

/** Lives outside the library package, so it uses only the public API. */
class NestedBucketTest {

    @Test
    void sumCoversOwnDiceAndParts() {
        var redicer = Redicer.withRandomProvider(sequence(2, 3, 4, 5, 6)).build();
        var sword = redicer.bucket().dice("2d6").cons(1);
        var bow = redicer.bucket().dice("d8").cons(-1);

        var result = redicer.bucket().dice("2d4").cons(10).bucket(sword).bucket(bow).roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(2, 3);
        assertThat(result.parts()).hasSize(2);
        assertThat(result.parts().get(0).sum()).isEqualTo(10);
        assertThat(result.parts().get(1).sum()).isEqualTo(5);
        assertThat(result.sum()).isEqualTo(5 + 10 + 10 + 5);
    }

    @Test
    void insertedBucketIsIndependentOfTheOuterOne() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2, 3)).build();
        var inner = redicer.bucket().dice("d6");

        var result = redicer.bucket().dice("d6").cons(100).threshold(3).bucket(inner).roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(101);
        assertThat(result.parts().get(0).sum()).isEqualTo(2);
        assertThat(result.parts().get(0).threshold()).isEmpty();
        assertThat(result.parts().get(0).constantPart()).isZero();
    }

    @Test
    void insertedBucketUsesItsOwnProvider() {
        var outer = Redicer.withRandomProvider(sequence(1)).build();
        var other = Redicer.withRandomProvider(sequence(6)).build();

        var result = outer.bucket().dice("d6").bucket(other.bucket().dice("d6")).roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(1);
        assertThat(result.parts().get(0).sum()).isEqualTo(6);
    }

    @Test
    void successesCoverPartsWithThreshold() {
        var redicer = Redicer.withRandomProvider(sequence(5, 2, 6, 1)).build();
        var strong = redicer.bucket().dice("2d6").threshold(5);
        var none = redicer.bucket().dice("d6");

        var result =
                redicer.bucket().dice("d6").threshold(4).bucket(strong).bucket(none).roll().get();

        assertThat(result.hasThreshold()).isTrue();
        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.successes()).extracting(DieResult::rolled).containsExactly(5, 6);
        assertThat(result.failures()).extracting(DieResult::rolled).containsExactly(2);
    }

    @Test
    void withoutAnyThresholdThereAreNoSuccesses() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2)).build();

        var result = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("d6")).roll().get();

        assertThat(result.hasThreshold()).isFalse();
        assertThatIllegalStateException().isThrownBy(result::successCount);
    }

    @Test
    void partsHaveTheirOwnCriticals() {
        var redicer = Redicer.withRandomProvider(sequence(19, 1, 6, 2)).build();
        var attack = redicer.bucket().dice("d20").criticalHitOn(19);
        var damage = redicer.bucket().dice("3d6").critical();

        var result = redicer.bucket().bucket(attack).bucket(damage).roll().get();

        assertThat(result.criticalHits()).extracting(DieResult::rolled).containsExactly(19, 6);
        assertThat(result.criticalMisses()).extracting(DieResult::rolled).containsExactly(1);
    }

    @Test
    void countsCoverTheParts() {
        var redicer = Redicer.withRandomProvider(sequence(1, 4, 2)).build();

        var result = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("2d4")).roll().get();

        assertThat(result.natural().toString())
                .isEqualTo(
                        "{CommonDice[pips=4]={1=0, 2=1, 3=0, 4=1}, "
                                + "CommonDice[pips=6]={1=1, 2=0, 3=0, 4=0, 5=0, 6=0}}");
    }

    @Test
    void truncatedCoversTheParts() {
        var redicer = Redicer.withRandomProvider(sequence(1, 6, 6, 6, 6)).build();

        var result = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("d6!")).roll().get();

        assertThat(result.truncated()).isTrue();
    }

    @Test
    void errorOfInsertedBucketIsReturned() {
        var redicer = Redicer.build();

        var result = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("2d6 +")).roll();

        assertThat(result.getLeft()).isInstanceOf(RollError.InvalidDescription.class);
    }

    @Test
    void cascadeDoesNotSupportInsertedBuckets() {
        var redicer = Redicer.build();
        var bucket = redicer.bucket().dice("d6").threshold(4).bucket(redicer.bucket().dice("d6"));

        assertThatIllegalStateException().isThrownBy(bucket::cascade);
    }

    @Test
    void againstUsesTheAggregatedResult() {
        var redicer = Redicer.withRandomProvider(sequence(5, 6, 2, 3)).build();
        var blue = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("d6").threshold(5));
        var red = redicer.bucket().dice("d6").threshold(4).bucket(redicer.bucket().dice("d6"));

        var result = blue.against(red).get();

        // blue 5 + 6 = 11 without a threshold on the own dice, but a part has one: 1 success
        // red: own die 2 (failure), part without a threshold is skipped: 0 successes
        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.BLUE_WINS);
        assertThat(result.margin()).isEqualTo(1);
    }

    @Test
    void bucketIsReusable() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2, 3, 4)).build();
        var bucket = redicer.bucket().dice("d6").bucket(redicer.bucket().dice("d6"));

        assertThat(bucket.roll().get().sum()).isEqualTo(3);
        assertThat(bucket.roll().get().sum()).isEqualTo(7);
    }

    @Test
    void nullIsRejected() {
        var bucket = Redicer.build().bucket();

        assertThatNullPointerException().isThrownBy(() -> bucket.bucket(null));
    }

    private static RandomProvider sequence(int... values) {
        var next = new AtomicInteger();
        DiceRandom random = (min, max) -> values[next.getAndIncrement()];
        return () -> random;
    }
}

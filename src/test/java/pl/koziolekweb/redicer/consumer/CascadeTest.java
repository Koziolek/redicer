package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.RollError;

/** Lives outside the library package, so it uses only the public API. */
class CascadeTest {

    @Test
    void rollsSuccessesAgain() {
        var redicer = Redicer.withRandomProvider(sequence(3, 2, 5, 2, 5)).build();

        var result = redicer.bucket().dice("3d6").cons(1).threshold("4+").cascade().roll().get();

        assertThat(result.first().successes()).hasSize(2);
        assertThat(result.second().dices()).hasSize(2);
        assertThat(result.second().dices().get(0).value()).isEqualTo(2);
        assertThat(result.second().threshold()).isEmpty();
        assertThat(result.sum()).isEqualTo(7);
    }

    @Test
    void modifiesEveryDieOfSecondRoll() {
        var redicer = Redicer.withRandomProvider(sequence(3, 2, 5, 2, 5)).build();

        var result =
                redicer.bucket()
                        .dice("3d6")
                        .cons(1)
                        .threshold("4+")
                        .cascade()
                        .cons(-2)
                        .roll()
                        .get();

        assertThat(result.second().dices().get(0).rolled()).isEqualTo(2);
        assertThat(result.second().dices().get(0).value()).isEqualTo(1);
        assertThat(result.second().dices().get(1).value()).isEqualTo(3);
        assertThat(result.sum()).isEqualTo(4);
    }

    @Test
    void rollsEverySuccessAsDieOfItsKind() {
        var redicer = Redicer.withRandomProvider(sequence(6, 7, 1, 8, 3)).build();

        var result = redicer.bucket().dice("d6").dice("d10").threshold(6).cascade().roll().get();

        assertThat(result.second().dices()).extracting("die").containsExactly(Dices.D6, Dices.D10);
        assertThat(result.countsByValue().keySet()).containsExactly(Dices.D6, Dices.D10);
    }

    @Test
    void givesNothingWithoutSuccess() {
        var redicer = Redicer.withRandomProvider(sequence(1, 2)).build();

        var result = redicer.bucket().dice("2d6").threshold(4).cascade().roll().get();

        assertThat(result.second().dices()).isEmpty();
        assertThat(result.sum()).isZero();
        assertThat(result.countsByValue()).isEmpty();
    }

    @Test
    void isReusable() {
        var cascade = Redicer.build().bucket().dice("2d6").threshold(1).cascade();

        assertThat(cascade.roll().get().second().dices()).hasSize(2);
        assertThat(cascade.roll().get().second().dices()).hasSize(2);
    }

    @Test
    void doesNotMoveModifiersOfFirstRollToSecond() {
        var redicer = Redicer.withRandomProvider(sequence(5, 1)).build();

        var result = redicer.bucket().dice("d6").cons(3).threshold(4).cascade().roll().get();

        assertThat(result.first().dices().get(0).value()).isEqualTo(8);
        assertThat(result.second().dices().get(0).value()).isEqualTo(1);
    }

    @Test
    void needsThreshold() {
        var bucket = Redicer.build().bucket().dice("2d6");

        assertThatIllegalStateException().isThrownBy(bucket::cascade);
    }

    @Test
    void reportsErrorOfBucket() {
        var cascade = Redicer.build().bucket().dice("2x6").threshold(4).cascade();

        assertThat(cascade.roll().getLeft()).isInstanceOf(RollError.InvalidDescription.class);
    }

    @Test
    void reportsOverflowOfSecondRoll() {
        var cascade =
                Redicer.build()
                        .bucket()
                        .dice("d6")
                        .threshold(1)
                        .cascade()
                        .cons(Integer.MAX_VALUE)
                        .cons(Integer.MAX_VALUE);

        assertThat(cascade.roll().getLeft()).isInstanceOf(RollError.Overflow.class);
    }

    private static RandomProvider sequence(int... values) {
        var next = new AtomicInteger();
        DiceRandom random = (min, max) -> values[next.getAndIncrement()];
        return () -> random;
    }
}

package pl.koziolekweb.redicer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BucketTest {

    /** Draws 1, 2, 3 and so on, so every draw can be told apart. */
    private final AtomicInteger draws = new AtomicInteger();

    private final RandomProvider counting = () -> (min, max) -> draws.incrementAndGet();

    private final Bucket empty = new Bucket(counting);

    @Test
    void rollsDiceWithModifier() {
        var result = empty.dice(2, Dices.D6).cons(2).roll().get();

        assertThat(result.dices())
                .containsExactly(new DieResult(Dices.D6, 1), new DieResult(Dices.D6, 2));
        assertThat(result.constantPart()).isEqualTo(2);
        assertThat(result.get()).isEqualTo(5);
    }

    @Test
    void sumsUpAndKeepsOrderOfDice() {
        var result =
                empty.cons(10)
                        .dice(1, Dices.D20)
                        .dice(2, Dices.D4)
                        .cons(-3)
                        .dice(1, Dices.D20)
                        .roll()
                        .get();

        assertThat(result.dices())
                .extracting(DieResult::die)
                .containsExactly(Dices.D20, Dices.D4, Dices.D4, Dices.D20);
        assertThat(result.constantPart()).isEqualTo(7);
        assertThat(result.get()).isEqualTo(1 + 2 + 3 + 4 + 7);
    }

    @Test
    void doesNotChangeWhenSomethingIsAdded() {
        var attack = empty.dice(1, Dices.D6);

        attack.dice(3, Dices.D8);
        attack.cons(100);

        var result = attack.roll().get();
        assertThat(result.dices()).extracting(DieResult::die).containsExactly(Dices.D6);
        assertThat(result.constantPart()).isZero();
        assertThat(empty.roll().get().dices()).isEmpty();
    }

    @Test
    void givesNewRollOnEveryCall() {
        var attack = empty.dice(1, Dices.D6).cons(2);

        assertThat(attack.roll().get().get()).isEqualTo(3);
        assertThat(attack.roll().get().get()).isEqualTo(4);
        assertThat(attack.roll().get().get()).isEqualTo(5);
    }

    @Test
    void rollsValuesFromTheRangeWithDefaultProvider() {
        var result = new Bucket(RandomProvider.threadLocal()).dice(1_000, Dices.D6).roll().get();

        assertThat(result.dices())
                .hasSize(1_000)
                .allSatisfy(die -> assertThat(die.value()).isBetween(1, 6));
    }

    @Test
    void givesZeroWhenEmpty() {
        var result = empty.roll().get();

        assertThat(result.dices()).isEmpty();
        assertThat(result.get()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveCount(int count) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> empty.dice(count, Dices.D6))
                .withMessage("count (" + count + ") must be greater than 0");
    }

    @Test
    void reportsOverflow() {
        var bucket = empty.cons(Integer.MAX_VALUE).cons(1);

        assertThat(bucket.roll().getLeft()).isEqualTo(new RollError.Overflow());
    }

    @Test
    void combinesDescriptionWithDiceAndModifiers() {
        var result = empty.dice("2d6").cons(2).dice(1, Dices.D8).dice("k4 - 1").roll().get();

        assertThat(result.dices())
                .extracting(DieResult::die)
                .containsExactly(Dices.D6, Dices.D6, Dices.D8, Dices.D4);
        assertThat(result.constantPart()).isEqualTo(1);
    }

    @Test
    void keepsContentWhenDescriptionIsAdded() {
        var attack = empty.dice(1, Dices.D6);

        attack.dice("d8");
        attack.dice("wrong");

        assertThat(attack.roll().get().dices())
                .extracting(DieResult::die)
                .containsExactly(Dices.D6);
    }

    @Test
    void returnsFirstErrorOfDescriptionOnEveryRoll() {
        var broken = empty.dice("d6 - d4").cons(2).dice("wrong").dice(1, Dices.D6).dice("d8");

        var error = broken.roll().getLeft();

        assertThat(error)
                .isEqualTo(
                        new RollError.InvalidDescription(
                                "d6 - d4", 5, "dice cannot be subtracted"));
        assertThat(error.message())
                .isEqualTo(
                        "invalid dice description \"d6 - d4\" at position 5: "
                                + "dice cannot be subtracted");
        assertThat(broken.roll().getLeft()).isEqualTo(error);
        assertThat(draws).hasValue(0);
    }
}

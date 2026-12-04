package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollException;
import pl.koziolekweb.redicer.result.RollResult;

/** Lives outside the library package, so it uses only the public API. */
class RollResultTest {

    private final DieResult low = new DieResult(Dices.D6, 3, 4);
    private final DieResult middle = new DieResult(Dices.D6, 2, 3);
    private final DieResult high = new DieResult(Dices.D6, 5, 6);

    @Test
    void splitsDiceIntoSuccessesAndFailures() {
        var result = new RollResult(List.of(low, middle, high), 0, Optional.of(4));

        assertThat(result.successes()).containsExactly(low, high);
        assertThat(result.failures()).containsExactly(middle);
        assertThat(result.sum()).isEqualTo(13);
    }

    @Test
    void successesAndFailuresCoverEveryDieOnce() {
        for (int threshold = 1; threshold <= 8; threshold++) {
            var result = new RollResult(List.of(low, middle, high), 0, Optional.of(threshold));

            assertThat(result.successes().size() + result.failures().size()).isEqualTo(3);
        }
    }

    @Test
    void refusesToSplitWithoutThreshold() {
        var result = new RollResult(List.of(low), 2);

        assertThat(result.threshold().isEmpty()).isTrue();
        assertThatIllegalStateException()
                .isThrownBy(result::successes)
                .withMessage("the roll has no threshold");
        assertThatIllegalStateException().isThrownBy(result::failures);
    }

    @Test
    void dieWithoutModifierHasTheSameValueAsRolled() {
        var die = new DieResult(Dices.D6, 4);

        assertThat(die.rolled()).isEqualTo(4);
        assertThat(die.value()).isEqualTo(4);
        assertThat(die).isEqualTo(new DieResult(Dices.D6, 4, 4));
    }

    @Test
    void copiesDiceAndRequiresThreshold() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RollResult(List.of(), 0, null))
                .withMessage("threshold");
    }

    @Test
    void countsDiceByValueIncludingZeros() {
        var values = new int[] {2, 4, 5, 5, 1, 6};
        var dice = Arrays.stream(values).mapToObj(v -> new DieResult(Dices.D6, v)).toList();

        var counts = new RollResult(dice, 0).countsByValue();

        assertThat(counts).containsOnlyKeys(Dices.D6);
        assertThat(counts.get(Dices.D6))
                .containsExactly(
                        Map.entry(1, 1),
                        Map.entry(2, 1),
                        Map.entry(3, 0),
                        Map.entry(4, 1),
                        Map.entry(5, 2),
                        Map.entry(6, 1));
        assertThatThrownBy(() -> counts.get(Dices.D6).put(7, 1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> counts.put(Dices.D8, Map.of()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void countsMixedDiceSeparately() {
        var result =
                new RollResult(
                        List.of(
                                new DieResult(Dices.D8, 3),
                                new DieResult(Dices.D6, 3),
                                new DieResult(Dices.D8, 8)),
                        0);

        var counts = result.countsByValue();

        assertThat(counts).containsOnlyKeys(Dices.D6, Dices.D8);
        assertThat(counts.keySet()).containsExactly(Dices.D6, Dices.D8);
        assertThat(counts.get(Dices.D6)).hasSize(6).containsEntry(3, 1);
        assertThat(counts.get(Dices.D8))
                .hasSize(8)
                .containsEntry(3, 1)
                .containsEntry(8, 1)
                .containsEntry(1, 0);
    }

    @Test
    void countsValuesRaisedByModifiersBeyondPips() {
        var result = new RollResult(List.of(new DieResult(Dices.D6, 5, 9)), 0, Optional.of(4));

        assertThat(result.countsByValue().get(Dices.D6))
                .hasSize(9)
                .containsEntry(9, 1)
                .containsEntry(5, 0);
    }

    @Test
    void countsNaturalValuesBeforeModifiers() {
        var result =
                new RollResult(
                        List.of(
                                new DieResult(Dices.D6, 1, 3),
                                new DieResult(Dices.D6, 6, 9),
                                new DieResult(Dices.D6, 1, 3),
                                new DieResult(Dices.D8, 8, 10)),
                        0,
                        Optional.of(4));

        var natural = result.natural();

        assertThat(natural.keySet()).containsExactly(Dices.D6, Dices.D8);
        assertThat(natural.get(Dices.D6))
                .containsExactly(
                        Map.entry(1, 2),
                        Map.entry(2, 0),
                        Map.entry(3, 0),
                        Map.entry(4, 0),
                        Map.entry(5, 0),
                        Map.entry(6, 1));
        assertThat(natural.get(Dices.D8)).hasSize(8).containsEntry(8, 1);
        assertThat(result.countsByValue().get(Dices.D6)).containsEntry(3, 2).containsEntry(9, 1);
        assertThatThrownBy(() -> natural.get(Dices.D6).put(7, 1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> natural.put(Dices.D4, Map.of()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void naturalEqualsCountsByValueWithoutModifiers() {
        var result =
                new RollResult(List.of(new DieResult(Dices.D6, 4), new DieResult(Dices.D6, 4)), 5);

        assertThat(result.natural()).isEqualTo(result.countsByValue());
    }

    @Test
    void noDiceGiveEmptyNatural() {
        assertThat(new RollResult(List.of(), 3).natural()).isEmpty();
    }

    @Test
    void noDiceGiveEmptyCounts() {
        assertThat(new RollResult(List.of(), 3).countsByValue()).isEmpty();
    }

    @Test
    void exceptionHoldsTheError() {
        var error = new RollError.Overflow();

        var exception = new RollException(error);

        assertThat(exception.error()).isSameAs(error);
        assertThat(exception).hasMessage(error.message());
        assertThatNullPointerException().isThrownBy(() -> new RollException(null));
    }

    @Test
    void countsSuccesses() {
        var result =
                new RollResult(
                        List.of(new DieResult(Dices.D6, 4, 4), new DieResult(Dices.D6, 2, 2)),
                        0,
                        java.util.Optional.of(4));

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.sum()).isEqualTo(6);
    }

    @Test
    void refusesSuccessCountWithoutThreshold() {
        var result = new RollResult(List.of(new DieResult(Dices.D6, 4)), 0);

        assertThatIllegalStateException().isThrownBy(result::successCount);
    }
}

package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.OppositeRollResult.Status;
import pl.koziolekweb.redicer.result.RollResult;

/** Lives outside the library package, so it uses only the public API. */
class OppositeRollResultTest {

    @ParameterizedTest
    @CsvSource({
        "7, 3, BLUE_WINS",
        "3, 7, RED_WINS",
        "5, 5, DRAW",
        "1, -1, BLUE_WINS",
        "-1, 1, RED_WINS",
        "0, 0, DRAW",
        "2147483647, -2147483648, BLUE_WINS",
        "-2147483648, 2147483647, RED_WINS",
    })
    void comparesTotals(int blue, int red, Status expected) {
        var result = new OppositeRollResult(constant(blue), constant(red));

        assertThat(result.status()).isEqualTo(expected);
    }

    @Test
    void comparesTotalsOfDiceWithModifiers() {
        var blue = new RollResult(List.of(new DieResult(Dices.D6, 2)), 3);
        var red = new RollResult(List.of(new DieResult(Dices.D20, 4)), 0);

        var result = new OppositeRollResult(blue, red);

        assertThat(result.status()).isEqualTo(Status.BLUE_WINS);
        assertThat(result.blue()).isSameAs(blue);
        assertThat(result.red()).isSameAs(red);
    }

    @Test
    void rejectsMissingResults() {
        var any = constant(1);

        assertThatNullPointerException()
                .isThrownBy(() -> new OppositeRollResult(null, any))
                .withMessage("blue");
        assertThatNullPointerException()
                .isThrownBy(() -> new OppositeRollResult(any, null))
                .withMessage("red");
    }

    private static RollResult constant(int value) {
        return new RollResult(List.of(), value);
    }

    @Test
    void comparesSuccessesWhenBothHaveThreshold() {
        var blue =
                new RollResult(
                        List.of(new DieResult(Dices.D6, 6, 6), new DieResult(Dices.D6, 5, 5)),
                        0,
                        Optional.of(4));
        var red =
                new RollResult(
                        List.of(new DieResult(Dices.D20, 20, 20), new DieResult(Dices.D20, 1, 1)),
                        0,
                        Optional.of(4));

        assertThat(new OppositeRollResult(blue, red).status()).isEqualTo(Status.BLUE_WINS);
    }

    @Test
    void cancelsSuccessesOfBothSides() {
        var blue = successes(5, 4);
        var red = successes(5, 1);

        assertThat(new OppositeRollResult(blue, red).margin()).isEqualTo(1);
        assertThat(new OppositeRollResult(red, blue).margin()).isEqualTo(1);
        assertThat(new OppositeRollResult(blue, blue).margin()).isZero();
        assertThat(new OppositeRollResult(blue, successes(1)).margin()).isEqualTo(2);
    }

    @Test
    void marginIsDifferenceOfTotalsWithoutThreshold() {
        assertThat(new OppositeRollResult(constant(7), constant(3)).margin()).isEqualTo(4);
        assertThat(new OppositeRollResult(constant(3), constant(7)).margin()).isEqualTo(4);
        assertThat(new OppositeRollResult(constant(5), constant(5)).margin()).isZero();
        assertThat(new OppositeRollResult(constant(-2), constant(3)).margin()).isEqualTo(5);
    }

    @Test
    void marginIsDifferenceOfTotalsWhenOnlyOneSideHasThreshold() {
        var withThreshold = successes(5, 6);
        var without = constant(3);

        assertThat(new OppositeRollResult(withThreshold, without).margin()).isEqualTo(8);
        assertThat(new OppositeRollResult(without, withThreshold).margin()).isEqualTo(8);
        assertThat(new OppositeRollResult(withThreshold, without).status())
                .isEqualTo(Status.BLUE_WINS);
    }

    @Test
    void marginAgreesWithStatus() {
        var results = List.of(constant(3), constant(7), successes(5, 6), successes(1), successes());

        for (var blue : results) {
            for (var red : results) {
                var fight = new OppositeRollResult(blue, red);

                assertThat(fight.margin() == 0).isEqualTo(fight.status() == Status.DRAW);
            }
        }
    }

    @Test
    void marginOfExtremeTotalsDoesNotWrap() {
        var fight =
                new OppositeRollResult(constant(Integer.MAX_VALUE), constant(Integer.MIN_VALUE));

        assertThat(fight.status()).isEqualTo(Status.BLUE_WINS);
        assertThatExceptionOfType(ArithmeticException.class).isThrownBy(fight::margin);
    }

    /** A roll with the threshold 4+ of d6 dice drawn with the given values. */
    private static RollResult successes(int... values) {
        var dices =
                Arrays.stream(values)
                        .mapToObj(value -> new DieResult(Dices.D6, value, value))
                        .toList();
        return new RollResult(dices, 0, Optional.of(4));
    }
}

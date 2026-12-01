package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.Dice;
import pl.koziolekweb.redicer.Dices;
import pl.koziolekweb.redicer.DieResult;
import pl.koziolekweb.redicer.RandomProvider;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.RollError;

/** Lives outside the library package, so it uses only the public API. */
class RedicerTest {

    private final AtomicInteger draws = new AtomicInteger();

    /** Always draws the highest value and counts the draws. */
    private final RandomProvider highest =
            () ->
                    (min, max) -> {
                        draws.incrementAndGet();
                        return max;
                    };

    private final Redicer redicer = Redicer.withRandomProvider(highest).build();

    @Test
    void rollsWithDefaultConfiguration() {
        var result = Redicer.build().roll("100d6 + 2").roll().get();

        assertThat(result.dices())
                .hasSize(100)
                .allSatisfy(die -> assertThat(die.value()).isBetween(1, 6));
        assertThat(result.constantPart()).isEqualTo(2);
    }

    @Test
    void rollsDescriptionWithConfiguredProvider() {
        var result = redicer.roll("2d6 + 2").roll().get();

        assertThat(result.get()).isEqualTo(14);
        assertThat(draws).hasValue(2);
    }

    @Test
    void rollsSingleDieAndConstant() {
        assertThat(redicer.roll(Dices.D20).roll().get().dices())
                .containsExactly(new DieResult(Dices.D20, 20));
        assertThat(redicer.roll(Dice.constant(-3)).roll().get().get()).isEqualTo(-3);
        assertThat(draws).hasValue(1);
    }

    @Test
    void givesOneOffRolls() {
        var cup = redicer.roll("d6");

        assertThat(cup.roll().isRight()).isTrue();
        assertThat(cup.roll().getLeft()).isEqualTo(new RollError.AlreadyRolled());
        assertThat(redicer.roll("d6").roll().isRight()).isTrue();
    }

    @Test
    void reportsInvalidDescriptionOnEveryRoll() {
        var cup = redicer.roll("2d6 +");
        var error = new RollError.InvalidDescription("2d6 +", 5, "expected dice or a number");

        assertThat(cup.roll().getLeft()).isEqualTo(error);
        assertThat(cup.roll().getLeft()).isEqualTo(error);
        assertThat(draws).hasValue(0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"d6", "1d6", "k6"})
    void readsSingleDie(String description) {
        assertThat(redicer.dice(description).get()).isEqualTo(Dices.D6);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2d6", "6", "d6+1"})
    void reportsDescriptionWhichIsNotSingleDie(String description) {
        assertThat(redicer.dice(description).getLeft())
                .isInstanceOfSatisfying(
                        RollError.InvalidDescription.class,
                        error -> assertThat(error.description()).isEqualTo(description));
    }

    @Test
    void givesEmptyBucketUsingConfiguredProvider() {
        assertThat(redicer.bucket().roll().get().dices()).isEmpty();
        assertThat(redicer.bucket().dice(1, Dices.D8).dice("d4").roll().get().get()).isEqualTo(12);
        assertThat(draws).hasValue(2);
    }

    @Test
    void requiresArguments() {
        assertThatNullPointerException().isThrownBy(() -> Redicer.withRandomProvider(null));
        assertThatNullPointerException().isThrownBy(() -> redicer.roll((String) null));
        assertThatNullPointerException().isThrownBy(() -> redicer.roll((Dice) null));
        assertThatNullPointerException().isThrownBy(() -> redicer.dice(null));
    }
}

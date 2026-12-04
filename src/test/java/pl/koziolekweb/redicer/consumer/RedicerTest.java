package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;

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

        assertThat(result.sum()).isEqualTo(14);
        assertThat(draws).hasValue(2);
    }

    @Test
    void rollsSingleDieAndConstant() {
        assertThat(redicer.roll(Dices.D20).roll().get().dices())
                .containsExactly(new DieResult(Dices.D20, 20));
        assertThat(redicer.roll(Dice.constant(-3)).roll().get().sum()).isEqualTo(-3);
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
        assertThat(redicer.bucket().dice(1, Dices.D8).dice("d4").roll().get().sum()).isEqualTo(12);
        assertThat(draws).hasValue(2);
    }

    @Test
    void requiresArguments() {
        assertThatNullPointerException().isThrownBy(() -> Redicer.withRandomProvider(null));
        assertThatNullPointerException().isThrownBy(() -> redicer.roll((String) null));
        assertThatNullPointerException().isThrownBy(() -> redicer.roll((Dice) null));
        assertThatNullPointerException().isThrownBy(() -> redicer.dice(null));
    }

    @Test
    void rollsTwoDescriptionsAgainstEachOther() {
        var result = redicer.opposite("2d6 + 2", "d20").get();

        assertThat(result.blue().sum()).isEqualTo(14);
        assertThat(result.red().sum()).isEqualTo(20);
        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(draws).hasValue(3);
    }

    @Test
    void reportsInvalidDescriptionOfOneSide() {
        var error = new RollError.InvalidDescription("2d6 +", 5, "expected dice or a number");

        assertThat(redicer.opposite("2d6 +", "d6").getLeft()).isEqualTo(error);
        assertThat(redicer.opposite("d6", "2d6 +").getLeft()).isEqualTo(error);
    }

    @Test
    void sumsErrorsOfBothDescriptions() {
        assertThat(redicer.opposite("d", "2d6 +").getLeft())
                .isInstanceOfSatisfying(
                        RollError.Combined.class,
                        sum -> {
                            assertThat(sum.first())
                                    .isInstanceOf(RollError.InvalidDescription.class);
                            assertThat(sum.second())
                                    .isEqualTo(
                                            new RollError.InvalidDescription(
                                                    "2d6 +", 5, "expected dice or a number"));
                        });
        assertThat(draws).hasValue(0);
    }

    @Test
    void requiresDescriptionsOfBothSides() {
        assertThatNullPointerException().isThrownBy(() -> redicer.opposite(null, "d6"));
        assertThatNullPointerException().isThrownBy(() -> redicer.opposite("d6", null));
    }

    @Test
    void rollsReadyBucketsAgainstEachOther() {
        var attack = redicer.bucket().dice("2d6 + 2");
        var defence = redicer.bucket().dice(1, Dices.D20);

        var result = redicer.opposite(attack, defence).get();

        assertThat(result.blue().sum()).isEqualTo(14);
        assertThat(result.red().sum()).isEqualTo(20);
        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(redicer.opposite(attack, defence).get().blue().sum()).isEqualTo(14);
        assertThat(draws).hasValue(6);
    }

    @Test
    void usesProvidersOfTheBucketsNotOfRedicer() {
        var low = Redicer.withRandomProvider(() -> (min, max) -> min).build().bucket().dice("d6");

        var result = redicer.opposite(low, redicer.bucket().dice("d6")).get();

        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(draws).hasValue(1);
    }

    @Test
    void sumsErrorsOfBothBuckets() {
        var blue = redicer.bucket().dice("d");
        var red = redicer.bucket().dice("2d6 +");

        assertThat(redicer.opposite(blue, red).getLeft()).isInstanceOf(RollError.Combined.class);
    }

    @Test
    void requiresBothBuckets() {
        var bucket = redicer.bucket();

        assertThatNullPointerException().isThrownBy(() -> redicer.opposite(null, bucket));
        assertThatNullPointerException().isThrownBy(() -> redicer.opposite(bucket, null));
    }

    @Test
    void readsThresholdFromDescription() {
        Redicer redicer = Redicer.withRandomProvider(sequence(3, 2, 5)).build();

        var result = redicer.roll("3d6+1 4+").roll().get();

        assertThat(result.threshold()).contains(4);
        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.failures()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"3d6 4", "3d6 +4+", "3d6 4+ 5+", "3d6 0+", "3d6 4+ +1", "4+"})
    void rejectsWrongThresholdInDescription(String description) {
        var error = Redicer.build().roll(description).roll();

        assertThat(error.isLeft()).isTrue();
        assertThat(error.getLeft()).isInstanceOf(RollError.InvalidDescription.class);
    }

    @Test
    void comparesSuccessesInOppositeDescriptions() {
        Redicer redicer = Redicer.withRandomProvider(sequence(6, 6, 1, 5, 4, 1)).build();

        var result = redicer.opposite("2d6 5+", "3d6 4+").get();

        assertThat(result.blue().successCount()).isEqualTo(2);
        assertThat(result.red().successCount()).isEqualTo(2);
        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.DRAW);
        assertThat(redicer.opposite("2d6 x+", "d6").isLeft()).isTrue();
    }

    private static RandomProvider sequence(int... values) {
        var next = new AtomicInteger();
        DiceRandom random = (min, max) -> values[next.getAndIncrement()];
        return () -> random;
    }
}

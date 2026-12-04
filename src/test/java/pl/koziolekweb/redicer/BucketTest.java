package pl.koziolekweb.redicer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.OppositeRollResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollException;
import pl.koziolekweb.redicer.result.RollResult;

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
        assertThat(result.sum()).isEqualTo(5);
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
        assertThat(result.sum()).isEqualTo(1 + 2 + 3 + 4 + 7);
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

        assertThat(attack.roll().get().sum()).isEqualTo(3);
        assertThat(attack.roll().get().sum()).isEqualTo(4);
        assertThat(attack.roll().get().sum()).isEqualTo(5);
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
        assertThat(result.sum()).isZero();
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

    @Test
    void rollsAgainstAnotherBucketBlueFirst() {
        var other = new Bucket(counting).dice(1, Dices.D20);

        var result = empty.dice(2, Dices.D6).cons(1).against(other).get();

        assertThat(result.blue().sum()).isEqualTo(1 + 2 + 1);
        assertThat(result.red().dices()).containsExactly(new DieResult(Dices.D20, 3));
        assertThat(result.status()).isEqualTo(OppositeRollResult.Status.BLUE_WINS);
        assertThat(draws).hasValue(3);
    }

    @Test
    void usesTheProviderOfEachSide() {
        var low = new Bucket(() -> (min, max) -> min).dice(1, Dices.D6);
        var high = new Bucket(() -> (min, max) -> max).dice(1, Dices.D6);

        assertThat(low.against(high).get().status()).isEqualTo(OppositeRollResult.Status.RED_WINS);
        assertThat(high.against(low).get().status()).isEqualTo(OppositeRollResult.Status.BLUE_WINS);
        assertThat(high.against(high).get().status()).isEqualTo(OppositeRollResult.Status.DRAW);
    }

    @Test
    void everyOppositeRollIsNew() {
        var blue = empty.dice(1, Dices.D6);
        var red = empty.dice(1, Dices.D6);

        assertThat(blue.against(red).get()).isNotEqualTo(blue.against(red).get());
    }

    @Test
    void reportsErrorOfTheFailingSide() {
        var valid = empty.dice(1, Dices.D6);
        var invalid = empty.dice("d6 -");
        var error = new RollError.InvalidDescription("d6 -", 4, "expected dice or a number");

        assertThat(invalid.against(valid).getLeft()).isEqualTo(error);
        assertThat(valid.against(invalid).getLeft()).isEqualTo(error);
    }

    @Test
    void sumsErrorsOfBothSides() {
        var blue = empty.dice("d6 -");
        var red = empty.cons(Integer.MAX_VALUE).cons(1);

        var error = blue.against(red).getLeft();

        assertThat(error)
                .isEqualTo(
                        new RollError.Combined(
                                new RollError.InvalidDescription(
                                        "d6 -", 4, "expected dice or a number"),
                                new RollError.Overflow()));
    }

    @Test
    void rollsValidSideEvenIfTheOtherIsInvalid() {
        var blue = empty.dice("x");
        var red = empty.dice(1, Dices.D6);

        assertThat(blue.against(red).isLeft()).isTrue();
        assertThat(draws).hasValue(1);
    }

    @Test
    void requiresOpponent() {
        assertThatNullPointerException().isThrownBy(() -> empty.against(null)).withMessage("other");
    }

    @Test
    void thresholdTurnsModifierIntoModifierOfEveryDie() {
        var result = empty.dice("2d6").cons(2).threshold("4+").roll().get();

        assertThat(result.dices())
                .containsExactly(new DieResult(Dices.D6, 1, 3), new DieResult(Dices.D6, 2, 4));
        assertThat(result.constantPart()).isZero();
        assertThat(result.threshold().get()).isEqualTo(4);
        assertThat(result.successes()).extracting(DieResult::rolled).containsExactly(2);
        assertThat(result.failures()).extracting(DieResult::rolled).containsExactly(1);
    }

    @Test
    void thresholdCanBeGivenAsNumberAndReplaced() {
        var bucket = empty.dice(2, Dices.D6).threshold("4+").threshold(2);

        assertThat(bucket.roll().get().threshold().get()).isEqualTo(2);
        assertThat(empty.dice(1, Dices.D6).roll().get().threshold().isEmpty()).isTrue();
    }

    @Test
    void thresholdSurvivesAddingDice() {
        var bucket = empty.threshold(2).dice(1, Dices.D6).dice("d6").cons(1);

        assertThat(bucket.roll().get().threshold().get()).isEqualTo(2);
        assertThat(bucket.roll().get().dices()).hasSize(2);
    }

    @Test
    void thresholdDoesNotChangeTheBucketItWasSetOn() {
        var bucket = empty.dice(1, Dices.D6);

        bucket.threshold(3);

        assertThat(bucket.roll().get().threshold().isEmpty()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveThreshold(int value) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> empty.threshold(value))
                .withMessage("threshold (" + value + ") must be greater than 0");
    }

    @Test
    void remembersFirstErrorOfThreshold() {
        var bucket = empty.dice(1, Dices.D6).threshold("4").threshold("5+").dice("x");
        var error = new RollError.InvalidDescription("4", 1, "expected '+' after the threshold");

        assertThat(bucket.roll().getLeft()).isEqualTo(error);
        assertThat(bucket.threshold(3).roll().getLeft()).isEqualTo(error);
        assertThat(draws).hasValue(0);
    }

    @Test
    void ignoresThresholdAfterInvalidDescription() {
        var bucket = empty.dice("x").threshold("4+");

        assertThat(bucket.roll().getLeft())
                .isInstanceOf(RollError.InvalidDescription.class)
                .extracting(error -> ((RollError.InvalidDescription) error).description())
                .isEqualTo("x");
    }

    @Test
    void triesRoll() {
        var result = empty.dice(2, Dices.D6).tryRoll();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.get().sum()).isEqualTo(3);
    }

    @Test
    void triesRollWithErrorAsException() {
        var result = empty.dice("d6 -").tryRoll();

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getCause())
                .isInstanceOfSatisfying(
                        RollException.class,
                        exception -> {
                            assertThat(exception.error())
                                    .isEqualTo(
                                            new RollError.InvalidDescription(
                                                    "d6 -", 4, "expected dice or a number"));
                            assertThat(exception).hasMessage(exception.error().message());
                        });
    }

    @Test
    void mapsTryRollLikeVavr() {
        var text = empty.dice(1, Dices.D6).tryRoll().map(RollResult::sum).map(String::valueOf);

        assertThat(text.get()).isEqualTo("1");
        assertThat(empty.dice("x").tryRoll().map(RollResult::sum).getOrElse(-1)).isEqualTo(-1);
    }
}

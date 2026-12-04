package pl.koziolekweb.redicer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.vavr.control.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollResult;

class RollTest {

    /** Always draws the highest value and remembers the requested ranges. */
    private final List<List<Integer>> ranges = new ArrayList<>();

    private final RandomProvider highest =
            () ->
                    (min, max) -> {
                        ranges.add(List.of(min, max));
                        return max;
                    };

    @Test
    void rollsEveryDieFromOneToItsPips() {
        var roll = new Roll(List.of(Dice.of(6), Dice.of(20)), highest);

        var result = roll.roll().get();

        assertThat(ranges).containsExactly(List.of(1, 6), List.of(1, 20));
        assertThat(result.dices())
                .containsExactly(
                        new DieResult(new CommonDice(6), 6), new DieResult(new CommonDice(20), 20));
        assertThat(result.constantPart()).isZero();
        assertThat(result.sum()).isEqualTo(26);
    }

    @Test
    void addsSignedModifiersWithoutRollingThem() {
        var dices = List.of(Dice.of(6), Dice.constant(2), Dice.of(6), Dice.constant(-5));

        var result = new Roll(dices, highest).roll().get();

        assertThat(ranges).hasSize(2);
        assertThat(result.dices()).hasSize(2);
        assertThat(result.constantPart()).isEqualTo(-3);
        assertThat(result.sum()).isEqualTo(9);
    }

    @Test
    void allowsNegativeTotal() {
        var result = new Roll(List.of(Dice.of(4), Dice.constant(-10)), highest).roll().get();

        assertThat(result.sum()).isEqualTo(-6);
    }

    @Test
    void rollsValuesFromTheRangeWithDefaultProvider() {
        var dices = IntStream.range(0, 1_000).mapToObj(i -> Dice.of(6)).toList();

        var result = new Roll(dices, RandomProvider.threadLocal()).roll().get();

        assertThat(result.dices())
                .hasSize(1_000)
                .allSatisfy(die -> assertThat(die.value()).isBetween(1, 6));
    }

    @Test
    void givesZeroForEmptyCup() {
        var result = new Roll(List.of(), highest).roll().get();

        assertThat(result.dices()).isEmpty();
        assertThat(result.sum()).isZero();
    }

    @Test
    void doesNotSeeLaterChangesOfSourceCollection() {
        var source = new ArrayList<Dice>(List.of(Dice.of(6)));
        var roll = new Roll(source, highest);

        source.add(Dice.constant(100));

        assertThat(roll.roll().get().sum()).isEqualTo(6);
    }

    @Test
    void returnsImmutableResult() {
        var source = new ArrayList<>(List.of(new DieResult(new CommonDice(6), 3)));
        var result = new RollResult(source, 1);

        source.clear();

        assertThat(result.sum()).isEqualTo(4);
        final List<DieResult> dices = result.dices();
        assertThatThrownBy(dices::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void canBeRolledOnlyOnce() {
        var roll = new Roll(List.of(Dice.of(6)), highest);

        assertThat(roll.roll().isRight()).isTrue();
        assertThat(roll.roll().getLeft()).isEqualTo(new RollError.AlreadyRolled());
        assertThat(roll.roll().getLeft()).isEqualTo(new RollError.AlreadyRolled());
        assertThat(ranges).hasSize(1);
    }

    @Test
    void givesOneResultToManyThreads() {
        var threads = 8;
        try (var executor = Executors.newFixedThreadPool(threads)) {
            for (int attempt = 0; attempt < 200; attempt++) {
                var roll = new Roll(List.of(Dice.of(6)), RandomProvider.threadLocal());
                var start = new CountDownLatch(1);
                var tasks =
                        IntStream.range(0, threads)
                                .mapToObj(
                                        i ->
                                                CompletableFuture.supplyAsync(
                                                        () -> rollAfter(start, roll), executor))
                                .toList();

                start.countDown();

                assertThat(tasks.stream().map(CompletableFuture::join))
                        .filteredOn(Either::isRight)
                        .hasSize(1);
            }
        }
    }

    @Test
    void reportsOverflowOfTotal() {
        var dices = List.of(Dice.of(6), Dice.constant(Integer.MAX_VALUE));

        assertThat(new Roll(dices, highest).roll().getLeft()).isEqualTo(new RollError.Overflow());
    }

    @Test
    void reportsOverflowOfConstantPart() {
        var dices = List.of(Dice.constant(Integer.MIN_VALUE), Dice.constant(-1), Dice.of(6));

        assertThat(new Roll(dices, highest).roll().getLeft()).isEqualTo(new RollError.Overflow());
    }

    @Test
    void acceptsModifiersWhichOverflowOnlyPartially() {
        var dices =
                List.of(
                        Dice.constant(Integer.MAX_VALUE),
                        Dice.constant(1),
                        Dice.constant(-10),
                        Dice.of(6));

        var result = new Roll(dices, highest).roll().get();

        assertThat(result.sum()).isEqualTo(Integer.MAX_VALUE - 3);
    }

    @Test
    void rejectsResultWithTotalOutOfInt() {
        var dices = List.of(new DieResult(new CommonDice(6), 1));

        assertThatThrownBy(() -> new RollResult(dices, Integer.MAX_VALUE))
                .isInstanceOf(ArithmeticException.class);
    }

    private static Either<RollError, RollResult> rollAfter(CountDownLatch start, Roll roll) {
        try {
            start.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        return roll.roll();
    }

    @Test
    void rollWithoutThresholdKeepsRolledValueAndModifierApart() {
        var result = new Roll(List.of(Dice.of(6), Dice.constant(2)), highest).roll().get();

        assertThat(result.threshold().isEmpty()).isTrue();
        assertThat(result.dices()).containsExactly(new DieResult(new CommonDice(6), 6, 6));
        assertThat(result.constantPart()).isEqualTo(2);
        assertThat(result.sum()).isEqualTo(8);
    }

    @Test
    void thresholdMovesModifiersToEveryDie() {
        var draws = List.of(3, 2, 5).iterator();
        RandomProvider provider = () -> (min, max) -> draws.next();
        var dices = List.of(Dice.of(6), Dice.of(6), Dice.constant(1), Dice.of(6));

        var result = new Roll(dices, provider, 4).roll().get();

        assertThat(result.dices())
                .containsExactly(
                        new DieResult(new CommonDice(6), 3, 4),
                        new DieResult(new CommonDice(6), 2, 3),
                        new DieResult(new CommonDice(6), 5, 6));
        assertThat(result.constantPart()).isZero();
        assertThat(result.sum()).isEqualTo(13);
        assertThat(result.threshold().get()).isEqualTo(4);
        assertThat(result.successes()).extracting(DieResult::value).containsExactly(4, 6);
        assertThat(result.failures()).extracting(DieResult::value).containsExactly(3);
    }

    @Test
    void thresholdNeverLowersDieBelowOne() {
        RandomProvider provider = () -> (min, max) -> 2;
        var dices = List.of(Dice.of(6), Dice.constant(-5));

        var result = new Roll(dices, provider, 2).roll().get();

        assertThat(result.dices()).containsExactly(new DieResult(new CommonDice(6), 2, 1));
        assertThat(result.failures()).hasSize(1);
        assertThat(result.successes()).isEmpty();
    }

    @Test
    void thresholdEqualToValueIsSuccess() {
        var result = new Roll(List.of(Dice.of(6)), highest, 6).roll().get();

        assertThat(result.successes()).hasSize(1);
        assertThat(result.failures()).isEmpty();
    }

    @Test
    void reportsOverflowOfModifiedDie() {
        RandomProvider provider = () -> (min, max) -> max;
        var dices = List.of(Dice.of(Integer.MAX_VALUE), Dice.constant(1));

        assertThat(new Roll(dices, provider, 1).roll().getLeft())
                .isEqualTo(new RollError.Overflow());
    }

    @Test
    void reportsOverflowOfModifiersWithThreshold() {
        var dices = List.of(Dice.of(6), Dice.constant(Integer.MAX_VALUE), Dice.constant(1));

        assertThat(new Roll(dices, highest, 1).roll().getLeft())
                .isEqualTo(new RollError.Overflow());
    }
}

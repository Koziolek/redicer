package pl.koziolekweb.redicer.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RandomProviderTest {

    private static final int DRAWS = 10_000;

    private final DiceRandom random = RandomProvider.threadLocal().get();

    @ParameterizedTest
    @CsvSource({
        "1, 6",
        "2147483646, 2147483647",
    })
    void drawsEveryValueOfClosedRange(int min, int max) {
        var values = IntStream.range(0, DRAWS).map(i -> random.nextInt(min, max)).boxed().toList();

        var expected = IntStream.rangeClosed(min, max).boxed().toList();
        assertThat(values).containsOnly(expected.toArray(Integer[]::new)).containsAll(expected);
    }

    @ParameterizedTest
    @CsvSource({"1", "20", "2147483647"})
    void returnsTheOnlyValueOfSingleValueRange(int value) {
        assertThat(random.nextInt(value, value)).isEqualTo(value);
    }

    @Test
    void acceptsWidestRange() {
        var values =
                IntStream.range(0, DRAWS)
                        .map(i -> random.nextInt(1, Integer.MAX_VALUE))
                        .boxed()
                        .toList();

        assertThat(values).isNotEmpty().allMatch(value -> value >= 1);
    }

    @ParameterizedTest
    @CsvSource({"0, 6", "-1, 6", "0, 0", "-6, -1", "-2147483648, 2147483647"})
    void rejectsNonPositiveMin(int min, int max) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> random.nextInt(min, max))
                .withMessage("min (" + min + ") must be greater than 0");
    }

    @ParameterizedTest
    @CsvSource({"2, 1", "6, -6", "2147483647, 1"})
    void rejectsMinGreaterThanMax(int min, int max) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> random.nextInt(min, max))
                .withMessageContaining("min (" + min + ")");
    }

    @Test
    void alwaysReturnsTheSameInstance() {
        var provider = RandomProvider.threadLocal();

        assertThat(provider.get())
                .isSameAs(provider.get())
                .isSameAs(RandomProvider.threadLocal().get());
    }

    @Test
    void sharedInstanceCanBeUsedByManyThreads() {
        try (var executor = Executors.newFixedThreadPool(4)) {
            List<CompletableFuture<Boolean>> tasks =
                    IntStream.range(0, 4)
                            .mapToObj(
                                    task ->
                                            CompletableFuture.supplyAsync(
                                                    this::allDrawsInRange, executor))
                            .toList();

            assertThat(tasks).isNotEmpty().allSatisfy(task -> assertThat(task.join()).isTrue());
        }
    }

    private boolean allDrawsInRange() {
        return IntStream.range(0, DRAWS)
                .map(i -> random.nextInt(1, 20))
                .allMatch(value -> value >= 1 && value <= 20);
    }
}

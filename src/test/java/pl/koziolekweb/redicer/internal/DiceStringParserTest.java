package pl.koziolekweb.redicer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;

class DiceStringParserTest {

    static Stream<Arguments> validDescriptions() {
        var d6 = Dice.of(6);
        return Stream.of(
                Arguments.of("d6", List.of(d6)),
                Arguments.of("D6", List.of(d6)),
                Arguments.of("k6", List.of(d6)),
                Arguments.of("2K10", List.of(Dice.of(10), Dice.of(10))),
                Arguments.of("2d6+2", List.of(d6, d6, Dice.constant(2))),
                Arguments.of("  2d6 \t+ 1  ", List.of(d6, d6, Dice.constant(1))),
                Arguments.of("2d6 + 1d4 - 1", List.of(d6, d6, Dice.of(4), Dice.constant(-1))),
                Arguments.of("2 + d6", List.of(Dice.constant(2), d6)),
                Arguments.of("+d6", List.of(d6)),
                Arguments.of("- 2 + d6", List.of(Dice.constant(-2), d6)),
                Arguments.of("5", List.of(Dice.constant(5))),
                Arguments.of("0", List.of(Dice.constant(0))),
                Arguments.of("007d006", Stream.generate(() -> d6).limit(7).toList()),
                Arguments.of("d2147483647", List.of(Dice.of(Integer.MAX_VALUE))),
                Arguments.of("2147483647", List.of(Dice.constant(Integer.MAX_VALUE))),
                Arguments.of("-2147483648", List.of(Dice.constant(Integer.MIN_VALUE))));
    }

    @ParameterizedTest
    @MethodSource("validDescriptions")
    void parsesDiceAndModifiersInOrderOfWriting(String description, List<Dice> expected) {
        assertThat(DiceStringParser.parseBucket(description).get())
                .containsExactlyElementsOf(expected);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            ignoreLeadingAndTrailingWhitespace = false,
            value = {
                "''|0",
                "'  '|2",
                "d|1",
                "d0|1",
                "0d6|0",
                "d-6|1",
                "-d4|1",
                "d6 - d4|5",
                "2d6+|4",
                "2d6++1|4",
                "2d6+-1|4",
                "2 d6|2",
                "d 6|1",
                "2d6 2|4",
                "2d6x|3",
                "2x6|1",
                "abc|0",
                "d6.5|2",
                "d2147483648|1",
                "2147483648|0",
                "-2147483649|1",
                "99999999999999999999d6|0",
                "1001d6|0",
                "1000d6+d6|7",
                "600d6+401d4|6",
                "٢d6|0",
            })
    void reportsPositionOfError(String description, int position) {
        var error = DiceStringParser.parseBucket(description).getLeft();

        assertThat(error.getErrorOffset()).isEqualTo(position);
        assertThat(error.getMessage()).isNotBlank();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1000d6", "600d6+400d4+5"})
    void acceptsDiceUpToTheLimit(String description) {
        assertThat(DiceStringParser.parseBucket(description).get())
                .filteredOn(CommonDice.class::isInstance)
                .hasSize(DiceStringParser.MAX_DICE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"d6", "1d6", " D6 ", "1k6"})
    void parsesSingleDie(String description) {
        assertThat(DiceStringParser.parseDice(description).get()).isEqualTo(Dice.of(6));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2d6", "0d6", "6", "+d6", "-d6", "d6+1", "d6 d6", "d0", "d"})
    void rejectsAnythingButSingleDie(String description) {
        assertThat(DiceStringParser.parseDice(description).isLeft()).isTrue();
    }

    @Test
    void shouldReturnErrorsWithoutStackTrace() {
        final var bucket = DiceStringParser.parseBucket("2d6 +");
        final var roll = DiceStringParser.parseRoll("2d6 - d4");
        final var die = DiceStringParser.parseDice("2d6+2");
        final var threshold = DiceStringParser.parseThreshold("4");

        assertThat(bucket.getLeft().getStackTrace()).isEmpty();
        assertThat(roll.getLeft().getStackTrace()).isEmpty();
        assertThat(die.getLeft().getStackTrace()).isEmpty();
        assertThat(threshold.getLeft().getStackTrace()).isEmpty();
        assertThat(bucket.getLeft().getMessage()).isNotBlank();
        assertThat(bucket.getLeft().getErrorOffset()).isPositive();
    }

    @Test
    void neverThrowsOnRandomText() {
        var random = new Random(1);
        var alphabet = "0123456789dDkK+- x";
        for (int i = 0; i < 20_000; i++) {
            var text =
                    random.ints(random.nextInt(12), 0, alphabet.length())
                            .mapToObj(index -> String.valueOf(alphabet.charAt(index)))
                            .collect(Collectors.joining());

            DiceStringParser.parseBucket(text)
                    .peekLeft(
                            error ->
                                    assertThat(error.getErrorOffset()).isBetween(0, text.length()));
            DiceStringParser.parseDice(text);
        }
    }

    @Test
    void requiresDescription() {
        assertThatNullPointerException().isThrownBy(() -> DiceStringParser.parseBucket(null));
        assertThatNullPointerException().isThrownBy(() -> DiceStringParser.parseDice(null));
    }

    @ParameterizedTest
    @CsvSource({
        "4+, 4",
        "1+, 1",
        "  12 \t+  , 12",
        "007+, 7",
        "2147483647+, 2147483647",
    })
    void parsesThreshold(String text, int expected) {
        assertThat(DiceStringParser.parseThreshold(text).get()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "''|0",
                "'  '|2",
                "+|0",
                "4|1",
                "4-|1",
                "4 +  x|5",
                "4++|2",
                "0+|0",
                "-4+|0",
                "d6+|0",
                "2147483648+|0",
                "99999999999999999999+|0",
            })
    void reportsPositionOfThresholdError(String text, int position) {
        var error = DiceStringParser.parseThreshold(text).getLeft();

        assertThat(error.getErrorOffset()).isEqualTo(position);
        assertThat(error.getMessage()).isNotBlank();
    }

    @Test
    void requiresThresholdDescription() {
        assertThatNullPointerException().isThrownBy(() -> DiceStringParser.parseThreshold(null));
    }
}

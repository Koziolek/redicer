package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.Dices;

/** Lives outside the library package, so it uses only the public API. */
class DicesTest {

    static Stream<Arguments> predefinedDice() {
        return Stream.of(
                Arguments.of(Dices.D2, 2),
                Arguments.of(Dices.D3, 3),
                Arguments.of(Dices.D4, 4),
                Arguments.of(Dices.D6, 6),
                Arguments.of(Dices.D8, 8),
                Arguments.of(Dices.D10, 10),
                Arguments.of(Dices.D12, 12),
                Arguments.of(Dices.D20, 20),
                Arguments.of(Dices.D100, 100));
    }

    @ParameterizedTest
    @MethodSource("predefinedDice")
    void equalsDieWithTheSamePips(CommonDice die, int pips) {
        assertThat(die.pips()).isEqualTo(pips);
        assertThat(die).isEqualTo(Dice.of(pips));
    }

    @Test
    void definesNoOtherDice() {
        assertThat(Dices.class.getFields())
                .extracting(Field::getName)
                .containsExactlyInAnyOrder(
                        "D2", "D3", "D4", "D6", "D8", "D10", "D12", "D20", "D100");
        assertThat(Dices.class.getFields())
                .allMatch(field -> Modifier.isStatic(field.getModifiers()))
                .allMatch(field -> Modifier.isFinal(field.getModifiers()));
    }

    @Test
    void cannotBeInstantiated() {
        assertThat(Modifier.isFinal(Dices.class.getModifiers())).isTrue();
        assertThat(Arrays.asList(Dices.class.getDeclaredConstructors()))
                .singleElement()
                .matches(constructor -> Modifier.isPrivate(constructor.getModifiers()));
    }
}

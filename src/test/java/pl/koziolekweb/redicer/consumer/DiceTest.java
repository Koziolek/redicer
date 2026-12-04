package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.ConstDice;
import pl.koziolekweb.redicer.dice.Dice;

/** Lives outside the library package, so it uses only the public API. */
class DiceTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 6, 7, 100, Integer.MAX_VALUE})
    void createsCommonDie(int pips) {
        assertThat(Dice.of(pips))
                .isEqualTo(new CommonDice(pips))
                .hasSameHashCodeAs(new CommonDice(pips))
                .isInstanceOfSatisfying(
                        CommonDice.class, die -> assertThat(die.pips()).isEqualTo(pips));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -6, Integer.MIN_VALUE})
    void rejectsNonPositivePips(int pips) {
        var message = "pips (" + pips + ") must be greater than 0";

        assertThatIllegalArgumentException().isThrownBy(() -> Dice.of(pips)).withMessage(message);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CommonDice(pips))
                .withMessage(message);
    }

    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -2, 0, 2, Integer.MAX_VALUE})
    void createsConstantModifierOfAnyValue(int value) {
        assertThat(Dice.constant(value))
                .isEqualTo(new ConstDice(value))
                .hasSameHashCodeAs(new ConstDice(value))
                .isInstanceOfSatisfying(
                        ConstDice.class, die -> assertThat(die.value()).isEqualTo(value));
    }

    @Test
    void differsByValueAndKind() {
        assertThat(Dice.of(6)).isNotEqualTo(Dice.of(8)).isNotEqualTo(Dice.constant(6));
    }
}

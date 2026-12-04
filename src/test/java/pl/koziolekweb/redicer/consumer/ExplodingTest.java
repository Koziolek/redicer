package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.dice.ExplodingDice;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;
import pl.koziolekweb.redicer.result.DieResult;
import pl.koziolekweb.redicer.result.RollError;

/** Lives outside the library package, so it uses only the public API. */
class ExplodingTest {

    @Test
    void rollsAgainOnHighestValue() {
        var redicer = Redicer.withRandomProvider(sequence(6, 6, 2, 3)).build();

        var result = redicer.roll("2d6!").roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(6, 6, 2, 3);
        assertThat(result.sum()).isEqualTo(17);
        assertThat(result.truncated()).isFalse();
    }

    @Test
    void explodesOnMinimum() {
        var redicer = Redicer.withRandomProvider(sequence(5, 4, 6, 1)).build();

        var result = redicer.roll("2d6!5+").roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(5, 4, 6, 1);
    }

    @Test
    void explodesOnlyMarkedDice() {
        var redicer = Redicer.withRandomProvider(sequence(6, 2, 3, 4, 1, 2)).build();

        var result = redicer.roll("d6! + d6 + 2d4!").roll().get();

        assertThat(result.dices()).extracting(DieResult::value).containsExactly(6, 2, 3, 4, 1, 2);
    }

    @Test
    void explosionStartsFromDrawnValue() {
        var redicer = Redicer.withRandomProvider(sequence(5, 2, 3)).build();

        var result = redicer.bucket().dice("2d6!5+").cons(-4).threshold(2).roll().get();

        assertThat(result.dices()).extracting(DieResult::rolled).containsExactly(5, 2, 3);
        assertThat(result.dices()).extracting(DieResult::value).containsExactly(1, 1, 1);
    }

    @Test
    void worksWithThresholdInDescription() {
        var redicer = Redicer.withRandomProvider(sequence(6, 4, 2)).build();

        var result = redicer.roll("2d6! 4+").roll().get();

        assertThat(result.dices()).hasSize(3);
        assertThat(result.successCount()).isEqualTo(2);
    }

    @Test
    void cutsTooLongChain() {
        RandomProvider always = () -> (min, max) -> max;
        var redicer = Redicer.withRandomProvider(always).build();

        var result = redicer.roll("d6!").roll().get();

        assertThat(result.truncated()).isTrue();
        assertThat(result.dices()).hasSize(4);
    }

    @Test
    void cutsChainAtConfiguredLimit() {
        RandomProvider always = () -> (min, max) -> max;
        var redicer = Redicer.withRandomProvider(always).maxExplosions(10).build();

        var rolled = redicer.roll("d6!").roll().get();
        var bucket = redicer.bucket().exploding(1, Dices.D6).roll().get();
        var opposite = redicer.opposite("d6!", "d6").get();

        assertThat(rolled.dices()).hasSize(11);
        assertThat(bucket.dices()).hasSize(11);
        assertThat(opposite.blue().dices()).hasSize(11);
    }

    @Test
    void doesNotExplodeWithZeroLimit() {
        RandomProvider always = () -> (min, max) -> max;
        var redicer = Redicer.withRandomProvider(always).maxExplosions(0).build();

        var result = redicer.roll("d6!").roll().get();

        assertThat(result.dices()).hasSize(1);
        assertThat(result.truncated()).isTrue();
    }

    @Test
    void refusesNegativeLimit() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Redicer.withRandomProvider(() -> null).maxExplosions(-1));
    }

    @Test
    void buildsFromBucketMethods() {
        var redicer = Redicer.withRandomProvider(sequence(6, 1, 4, 1)).build();

        var highest = redicer.bucket().exploding(1, Dices.D6).roll().get();
        var minimum = redicer.bucket().exploding(1, Dices.D6, 4).roll().get();

        assertThat(highest.dices()).hasSize(2);
        assertThat(minimum.dices()).hasSize(2);
    }

    @Test
    void createsDice() {
        assertThat(Dice.exploding(8)).isEqualTo(new ExplodingDice(new CommonDice(8), 8));
        assertThat(Dice.exploding(8, 7)).isEqualTo(new ExplodingDice(new CommonDice(8), 7));
    }

    @Test
    void rollsExplodingDie() {
        var redicer = Redicer.withRandomProvider(sequence(4, 4, 1)).build();

        var result = redicer.roll(Dice.exploding(4)).roll().get();

        assertThat(result.sum()).isEqualTo(9);
    }

    @Test
    void refusesWrongMinimum() {
        assertThatIllegalArgumentException().isThrownBy(() -> Dice.exploding(6, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> Dice.exploding(6, 7));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Redicer.build().bucket().exploding(0, Dices.D6));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2d6!0+", "2d6!7+", "2d6!5", "2d6!!", "-d6!", "d6 !", "2d6!5+2"})
    void rejectsWrongDescription(String description) {
        var error = Redicer.build().roll(description).roll();

        assertThat(error.getLeft()).isInstanceOf(RollError.InvalidDescription.class);
    }

    private static RandomProvider sequence(int... values) {
        var next = new AtomicInteger();
        DiceRandom random = (min, max) -> values[next.getAndIncrement()];
        return () -> random;
    }
}

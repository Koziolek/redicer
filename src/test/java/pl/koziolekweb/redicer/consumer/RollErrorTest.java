package pl.koziolekweb.redicer.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import pl.koziolekweb.redicer.result.RollError;

/** Lives outside the library package, so it uses only the public API. */
class RollErrorTest {

    private static final RollError OVERFLOW = new RollError.Overflow();
    private static final RollError ROLLED = new RollError.AlreadyRolled();
    private static final RollError INVALID = new RollError.InvalidDescription("d", 1, "bad");

    @Test
    void sumsTwoErrors() {
        var sum = OVERFLOW.and(INVALID);

        assertThat(sum).isEqualTo(new RollError.Combined(OVERFLOW, INVALID));
        assertThat(sum)
                .isInstanceOfSatisfying(
                        RollError.Combined.class,
                        combined -> {
                            assertThat(combined.first()).isSameAs(OVERFLOW);
                            assertThat(combined.second()).isSameAs(INVALID);
                        });
    }

    @Test
    void joinsMessagesInOrder() {
        assertThat(OVERFLOW.and(INVALID).message())
                .isEqualTo(OVERFLOW.message() + "; " + INVALID.message());
        assertThat(INVALID.and(OVERFLOW).message())
                .isEqualTo(INVALID.message() + "; " + OVERFLOW.message());
    }

    @Test
    void sumMayBePartOfAnotherSum() {
        var sum = OVERFLOW.and(ROLLED).and(INVALID);

        assertThat(sum.message())
                .isEqualTo(OVERFLOW.message() + "; " + ROLLED.message() + "; " + INVALID.message());
    }

    @Test
    void sumOfEqualErrorsIsKept() {
        assertThat(OVERFLOW.and(OVERFLOW))
                .isEqualTo(new RollError.Combined(OVERFLOW, new RollError.Overflow()));
        assertThat(OVERFLOW.and(OVERFLOW).message())
                .isEqualTo(OVERFLOW.message() + "; " + OVERFLOW.message());
    }

    @Test
    void rejectsMissingErrors() {
        assertThatNullPointerException().isThrownBy(() -> OVERFLOW.and(null)).withMessage("second");
        assertThatNullPointerException()
                .isThrownBy(() -> new RollError.Combined(null, OVERFLOW))
                .withMessage("first");
    }
}

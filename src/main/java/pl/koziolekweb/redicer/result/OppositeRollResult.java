package pl.koziolekweb.redicer.result;

import java.util.Objects;

/**
 * Immutable result of two opposite rolls, for example an attack against a defence. The side with
 * the higher total wins; equal totals are a draw. If both rolls have a threshold, the numbers of
 * successes are compared instead of the totals.
 *
 * @param blue the result of the first side
 * @param red the result of the second side
 */
public record OppositeRollResult(RollResult blue, RollResult red) {

    /**
     * Checks that both results are present.
     *
     * @throws NullPointerException if a result is {@code null}
     */
    public OppositeRollResult {
        Objects.requireNonNull(blue, "blue");
        Objects.requireNonNull(red, "red");
    }

    /**
     * Compares the totals of both rolls, or the numbers of successes if both have a threshold.
     *
     * @return the side with the higher result, or {@link Status#DRAW}
     */
    public Status status() {
        int comparison = Long.signum(blueScore() - redScore());
        if (comparison > 0) {
            return Status.BLUE_WINS;
        }
        return comparison < 0 ? Status.RED_WINS : Status.DRAW;
    }

    /**
     * Returns how far ahead the winner is, by the same measure as {@link #status()}. If both rolls
     * have a threshold, the successes of both sides cancel each other: every success of one side
     * removes one success of the other, so the winner keeps the difference. Otherwise it is the
     * difference of the totals.
     *
     * @return the difference, 0 for a draw; it is never negative
     * @throws ArithmeticException if the difference of the totals does not fit in an {@code int}
     */
    public int margin() {
        return Math.toIntExact(Math.abs(blueScore() - redScore()));
    }

    private long blueScore() {
        return score(blue);
    }

    private long redScore() {
        return score(red);
    }

    /** The successes if both rolls have a threshold, the total otherwise. */
    private long score(RollResult result) {
        return bySuccesses() ? result.successCount() : result.sum();
    }

    private boolean bySuccesses() {
        return blue.hasThreshold() && red.hasThreshold();
    }

    /** Who won the opposite rolls. */
    public enum Status {
        /** The total of the blue side is higher. */
        BLUE_WINS,
        /** The total of the red side is higher. */
        RED_WINS,
        /** The totals are equal. */
        DRAW
    }
}

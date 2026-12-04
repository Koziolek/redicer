package pl.koziolekweb.redicer;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.ExplodingDice;
import pl.koziolekweb.redicer.result.Critical;

/**
 * The declaration of critical hits and misses of a bucket. Without a declaration no die is
 * critical. A side without an explicit value uses the default of every die: a miss on 1, a hit on
 * its pips (none on a die with one pip).
 *
 * @param hit true if critical hits are declared
 * @param hitOn the lowest natural value of a hit, {@code null} for the pips of every die
 * @param miss true if critical misses are declared
 * @param missOn the highest natural value of a miss, {@code null} for 1
 */
record Criticals(boolean hit, Integer hitOn, boolean miss, Integer missOn) {

    /** Nothing is critical. */
    static final Criticals NONE = new Criticals(false, null, false, null);

    /** Declares both sides, keeping the explicit values. */
    Criticals both() {
        return new Criticals(true, hitOn, true, missOn);
    }

    /** Declares critical hits on {@code minimum} and more. */
    Criticals hitOn(int minimum) {
        requirePositive("criticalHitOn", minimum);
        return new Criticals(true, minimum, miss, missOn);
    }

    /** Declares critical misses on {@code maximum} and less. */
    Criticals missOn(int maximum) {
        requirePositive("criticalMissOn", maximum);
        return new Criticals(hit, hitOn, true, maximum);
    }

    /**
     * Checks the declaration against the dice.
     *
     * @throws IllegalArgumentException if the ranges overlap, or an explicit value is used with
     *     dice of different kinds or is outside {@code 1..pips}
     */
    void validate(List<? extends Dice> dices) {
        if (hitOn != null && missOn != null && missOn >= hitOn) {
            throw new IllegalArgumentException(
                    "critical miss on " + missOn + " overlaps critical hit on " + hitOn);
        }
        Set<CommonDice> kinds = new LinkedHashSet<>();
        for (Dice dice : dices) {
            switch (dice) {
                case CommonDice common -> kinds.add(common);
                case ExplodingDice exploding -> kinds.add(exploding.die());
                default -> {}
            }
        }
        if ((hitOn != null || missOn != null) && kinds.size() > 1) {
            throw new IllegalArgumentException(
                    "an explicit critical value is ambiguous for dice of different kinds: "
                            + kinds);
        }
        for (CommonDice kind : kinds) {
            checkRange("critical hit", hitOn, kind);
            checkRange("critical miss", missOn, kind);
            if (hit && miss && hitLimit(kind) <= missLimit(kind)) {
                throw new IllegalArgumentException(
                        "critical miss on "
                                + missLimit(kind)
                                + " overlaps critical hit on "
                                + hitLimit(kind)
                                + " of "
                                + kind);
            }
        }
    }

    /** Returns the critical state of a die rolled with the natural value {@code rolled}. */
    Critical classify(CommonDice die, int rolled) {
        if (miss && rolled <= missLimit(die)) {
            return Critical.MISS;
        }
        if (hit && rolled >= hitLimit(die)) {
            return Critical.HIT;
        }
        return Critical.NONE;
    }

    private int hitLimit(CommonDice die) {
        if (hitOn != null) {
            return hitOn;
        }
        return die.pips() > 1 ? die.pips() : Integer.MAX_VALUE;
    }

    private int missLimit(CommonDice die) {
        return missOn != null ? missOn : 1;
    }

    private static void requirePositive(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " (" + value + ") must be greater than 0");
        }
    }

    private static void checkRange(String name, Integer value, CommonDice kind) {
        if (value != null && value > kind.pips()) {
            throw new IllegalArgumentException(
                    name + " on " + value + " is outside 1.." + kind.pips() + " of " + kind);
        }
    }
}

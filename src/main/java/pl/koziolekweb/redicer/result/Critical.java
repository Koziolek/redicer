package pl.koziolekweb.redicer.result;

/**
 * The critical state of a rolled die, decided by its natural value ({@link DieResult#rolled()}).
 */
public enum Critical {
    /** The die is not critical. */
    NONE,
    /** A critical hit: the die is a success whatever its value and the threshold. */
    HIT,
    /** A critical miss: the die is a failure whatever its value and the threshold. */
    MISS
}

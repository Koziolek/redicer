package pl.koziolekweb.redicer.random;

import java.util.concurrent.ThreadLocalRandom;

/** Default {@link DiceRandom}; stateless, the random state belongs to the calling thread. */
enum ThreadLocalDiceRandom implements DiceRandom {
    INSTANCE;

    @Override
    public int nextInt(int min, int max) {
        if (min <= 0) {
            throw new IllegalArgumentException("min (" + min + ") must be greater than 0");
        }
        if (min > max) {
            throw new IllegalArgumentException(
                    "min (" + min + ") must not be greater than max (" + max + ")");
        }
        // The bound of nextInt is exclusive. Drawing from min - 1 (at least 0) up to max, without
        // max, and adding 1 gives min..max and cannot overflow even for max == Integer.MAX_VALUE.
        return ThreadLocalRandom.current().nextInt(min - 1, max) + 1;
    }
}

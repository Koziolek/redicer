package pl.koziolekweb.redicer;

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
        // The bound of nextLong is exclusive; long arithmetic keeps max + 1 from overflowing.
        return (int) ThreadLocalRandom.current().nextLong(min, max + 1L);
    }
}

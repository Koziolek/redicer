package pl.koziolekweb.redicer.random;

/**
 * Source of the configured {@link DiceRandom}. A roll is {@code provider.get().nextInt(min, max)}.
 *
 * <p>An implementation decides whether {@link #get()} returns a shared instance or a new one.
 */
@FunctionalInterface
public interface RandomProvider {

    /**
     * Returns the generator to roll with.
     *
     * @return a configured generator, never {@code null}
     */
    DiceRandom get();

    /**
     * Returns the default provider, backed by {@link java.util.concurrent.ThreadLocalRandom}. Its
     * {@link #get()} always returns the same instance, which is safe to share between threads.
     *
     * @return the default provider
     */
    static RandomProvider threadLocal() {
        return () -> ThreadLocalDiceRandom.INSTANCE;
    }
}

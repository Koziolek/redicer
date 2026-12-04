package pl.koziolekweb.redicer.random;

/** Random number generator used to roll dice. */
@FunctionalInterface
public interface DiceRandom {

    /**
     * Returns a random value from the closed range {@code min..max}.
     *
     * @param min the lowest possible value, inclusive; must be greater than 0
     * @param max the highest possible value, inclusive; for a die this is its number of pips
     * @return a value not lower than {@code min} and not greater than {@code max}
     * @throws IllegalArgumentException if {@code min} is not greater than 0 or is greater than
     *     {@code max}
     */
    int nextInt(int min, int max);
}

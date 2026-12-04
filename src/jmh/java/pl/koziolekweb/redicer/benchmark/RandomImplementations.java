package pl.koziolekweb.redicer.benchmark;

import java.security.SecureRandom;
import java.util.Random;
import java.util.SplittableRandom;
import pl.koziolekweb.redicer.random.DiceRandom;
import pl.koziolekweb.redicer.random.RandomProvider;

/**
 * The {@link DiceRandom} implementations compared by the benchmarks. Besides the default provider,
 * they are lambdas a user could plug in with {@code Redicer.withRandomProvider(...)}, so they have
 * to honour the same range {@code min..max} as the default one.
 *
 * <p>Thread safety: {@code threadLocal}, {@code random} and {@code secure} may be shared between
 * threads; {@code splittable} may not ({@link SplittableRandom} is not thread safe), so it is used
 * only with one instance per thread.
 */
final class RandomImplementations {

    private RandomImplementations() {}

    static DiceRandom create(String implementation) {
        return switch (implementation) {
            case "threadLocal" -> RandomProvider.threadLocal().get();
            case "random" -> {
                Random source = new Random();
                yield (min, max) -> min + source.nextInt(max - min + 1);
            }
            case "splittable" -> {
                SplittableRandom source = new SplittableRandom();
                yield (min, max) -> min + source.nextInt(max - min + 1);
            }
            case "secure" -> {
                SecureRandom source = new SecureRandom();
                yield (min, max) -> min + source.nextInt(max - min + 1);
            }
            default -> throw new IllegalArgumentException(implementation);
        };
    }
}

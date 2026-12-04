package pl.koziolekweb.redicer.benchmark;

import java.security.SecureRandom;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/**
 * Throughput of the bare generators, with no {@code DiceRandom} around them, in draws per
 * microsecond, for one thread. It tells how much of the result of {@link
 * DiceRandomThroughputBenchmark} is the generator and how much is the {@code DiceRandom} layer
 * (interface call, validation, range arithmetic).
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(3)
@State(Scope.Benchmark)
public class RawRandomBaselineBenchmark {

    /** Number of pips of the die: a small one, a d20 and a d100. */
    @Param({"6", "20", "100"})
    public int pips;

    private final Random random = new Random();
    private final SplittableRandom splittable = new SplittableRandom();
    private final SecureRandom secure = new SecureRandom();

    @Benchmark
    public int threadLocal() {
        return ThreadLocalRandom.current().nextInt(1, pips + 1);
    }

    @Benchmark
    public int random() {
        return 1 + random.nextInt(pips);
    }

    @Benchmark
    public int splittable() {
        return 1 + splittable.nextInt(pips);
    }

    @Benchmark
    public int secure() {
        return 1 + secure.nextInt(pips);
    }
}

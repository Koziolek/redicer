package pl.koziolekweb.redicer.benchmark;

import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import pl.koziolekweb.redicer.random.DiceRandom;

/**
 * Throughput of {@link DiceRandom} implementations, in draws per microsecond, for one thread. The
 * default {@code RandomProvider.threadLocal()} is compared with generators a user could plug in
 * (see {@link RandomImplementations}). For four threads see {@link DiceRandomSharedBenchmark}; for
 * the cost of the generators without {@code DiceRandom} see {@link RawRandomBaselineBenchmark}.
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(3)
@State(Scope.Benchmark)
public class DiceRandomThroughputBenchmark {

    @Param({"threadLocal", "random", "splittable", "secure"})
    public String implementation;

    /** Number of pips of the die: a small one, a d20 and a d100. */
    @Param({"6", "20", "100"})
    public int pips;

    private DiceRandom random;

    @Setup
    public void setUp() {
        random = RandomImplementations.create(implementation);
    }

    @Benchmark
    public int draw() {
        return random.nextInt(1, pips);
    }
}

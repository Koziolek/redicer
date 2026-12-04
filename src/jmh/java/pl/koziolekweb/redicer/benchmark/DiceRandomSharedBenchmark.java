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
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;
import pl.koziolekweb.redicer.random.DiceRandom;

/**
 * Throughput of {@link DiceRandom} for four threads sharing one instance, in draws per microsecond,
 * as they do with a shared {@code Redicer}. Only the implementations which may be shared between
 * threads are here; {@code splittable} is left out, because {@link java.util.SplittableRandom} is
 * not thread safe (see {@link RandomImplementations}).
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(3)
@Threads(4)
@State(Scope.Benchmark)
public class DiceRandomSharedBenchmark {

    @Param({"threadLocal", "random", "secure"})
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
    public int drawShared() {
        return random.nextInt(1, pips);
    }
}

package pl.koziolekweb.redicer.benchmark;

import io.vavr.control.Either;
import java.text.ParseException;
import java.util.List;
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
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.internal.DiceStringParser;
import pl.koziolekweb.redicer.internal.DiceStringParser.ParsedRoll;

/**
 * Cost of reading descriptions with {@link DiceStringParser}: the valid and the invalid ones, the
 * shortest and the longest allowed (1000 dice). Results are returned, so JMH consumes them.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class DiceStringParserBenchmark {

    /** Descriptions for the bucket, roll and die readers; the labels tell the shape. */
    @State(Scope.Benchmark)
    public static class Descriptions {

        @Param({
            "d6",
            "2d6+2",
            "  2d6 \t+ 1d4 - 1  ",
            "2d6!5+ + d4",
            "1000d6",
            "2d6 - d4",
            "2d6 +",
            "1001d6"
        })
        public String description;

        String withThreshold;

        @Setup
        public void setUp() {
            withThreshold = description + " 4+";
        }
    }

    /** Thresholds for the threshold reader, which does not depend on the descriptions. */
    @State(Scope.Benchmark)
    public static class Thresholds {

        @Param({"4+", "10+", "2147483647+", "+", "4"})
        public String threshold;
    }

    @Benchmark
    public Either<ParseException, List<Dice>> parseBucket(Descriptions input) {
        return DiceStringParser.parseBucket(input.description);
    }

    @Benchmark
    public Either<ParseException, ParsedRoll> parseRoll(Descriptions input) {
        return DiceStringParser.parseRoll(input.description);
    }

    /** The same description with a threshold at the end; invalid ones stay invalid. */
    @Benchmark
    public Either<ParseException, ParsedRoll> parseRollWithThreshold(Descriptions input) {
        return DiceStringParser.parseRoll(input.withThreshold);
    }

    /** Only {@code d6} is a single die; the other descriptions take the error path. */
    @Benchmark
    public Either<ParseException, CommonDice> parseDie(Descriptions input) {
        return DiceStringParser.parseDice(input.description);
    }

    @Benchmark
    public Either<ParseException, Integer> parseThreshold(Thresholds input) {
        return DiceStringParser.parseThreshold(input.threshold);
    }
}

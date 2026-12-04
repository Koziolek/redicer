package pl.koziolekweb.redicer.benchmark;

import io.vavr.control.Either;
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
import pl.koziolekweb.redicer.Bucket;
import pl.koziolekweb.redicer.Redicer;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.Dices;
import pl.koziolekweb.redicer.result.RollError;
import pl.koziolekweb.redicer.result.RollResult;

/**
 * Making the same dice with the builder ({@code dice(count, die)}, {@code cons}, {@code threshold})
 * and with the parser ({@code dice("2d6+2")}), only through the public API. Every shape has one
 * description and the builder calls which give an equal bucket. The {@code create...} pairs measure
 * the making of a bucket, the {@code createAndRoll...} pairs add one roll, to show how much of it
 * the making is.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(3)
public class BucketCreationBenchmark {

    /** The shapes of a bucket; the label is the description which the builder repeats. */
    @State(Scope.Benchmark)
    public static class Shapes {

        @Param({"2d6+2", "2d6 + 1d4 - 1", "2d6!5+ + d4", "3d6+1 4+", "1000d6"})
        public String shape;

        Redicer redicer;
        Bucket empty;
        int index;

        @Setup
        public void setUp() {
            redicer = Redicer.build();
            empty = redicer.bucket();
            // the index keeps the String switch out of the measured code
            index =
                    switch (shape) {
                        case "2d6+2" -> 0;
                        case "2d6 + 1d4 - 1" -> 1;
                        case "2d6!5+ + d4" -> 2;
                        case "3d6+1 4+" -> 3;
                        case "1000d6" -> 4;
                        default -> throw new IllegalStateException(shape);
                    };
        }

        Bucket fromBuilder() {
            return switch (index) {
                case 0 -> empty.dice(2, Dices.D6).cons(2);
                case 1 -> empty.dice(2, Dices.D6).dice(1, Dices.D4).cons(-1);
                case 2 -> empty.exploding(2, Dices.D6, 5).dice(1, Dices.D4);
                case 3 -> empty.dice(3, Dices.D6).cons(1).threshold(4);
                default -> empty.dice(1000, Dices.D6);
            };
        }

        Bucket fromParser() {
            // a description with a threshold is not read by Bucket.dice(String)
            return index == 3 ? empty.dice("3d6+1").threshold("4+") : empty.dice(shape);
        }
    }

    @Benchmark
    public Bucket createWithBuilder(Shapes shapes) {
        return shapes.fromBuilder();
    }

    @Benchmark
    public Bucket createWithParser(Shapes shapes) {
        return shapes.fromParser();
    }

    @Benchmark
    public Either<RollError, RollResult> createAndRollWithBuilder(Shapes shapes) {
        return shapes.fromBuilder().roll();
    }

    @Benchmark
    public Either<RollError, RollResult> createAndRollWithParser(Shapes shapes) {
        return shapes.fromParser().roll();
    }

    /** A single die, which is the smallest thing to make: the factory against the reader. */
    @State(Scope.Benchmark)
    public static class SingleDie {

        Redicer redicer;
        int pips = 6; // not a constant, so the factory is not folded away

        @Setup
        public void setUp() {
            redicer = Redicer.build();
        }
    }

    @Benchmark
    public Dice singleDieWithFactory(SingleDie state) {
        return Dice.of(state.pips);
    }

    @Benchmark
    public Either<RollError, CommonDice> singleDieWithParser(SingleDie state) {
        return state.redicer.dice("d6");
    }
}

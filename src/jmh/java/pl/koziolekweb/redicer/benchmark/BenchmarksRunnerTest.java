package pl.koziolekweb.redicer.benchmark;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;

/**
 * Runs the JMH benchmarks from JUnit, only in the Maven profile {@code benchmarks}.
 *
 * <p>System properties: {@code jmh.include} (regular expression matched against benchmark names),
 * {@code jmh.result} (JSON result file) and {@code jmh.quick=true} (one short iteration without a
 * fork, to check that benchmarks work; the numbers are meaningless) and {@code jmh.jvmArgs} (extra
 * JVM arguments of the forks, separated by spaces, e.g. {@code -XX:-StackTraceInThrowable}).
 */
class BenchmarksRunnerTest {

    private static final String DEFAULT_INCLUDE = "pl\\.koziolekweb\\.redicer\\..*";
    private static final String DEFAULT_RESULT = "target/jmh/benchmarks.json";

    @Test
    void shouldRunBenchmarksAndWriteJsonReport() throws RunnerException, IOException {
        final Path result = Path.of(System.getProperty("jmh.result", DEFAULT_RESULT));
        Files.createDirectories(result.toAbsolutePath().getParent());

        final OptionsBuilder options = new OptionsBuilder();
        options.include(System.getProperty("jmh.include", DEFAULT_INCLUDE))
                .shouldFailOnError(true)
                .resultFormat(ResultFormatType.JSON)
                .result(result.toString());
        final String jvmArgs = System.getProperty("jmh.jvmArgs", "").trim();
        if (!jvmArgs.isEmpty()) {
            options.jvmArgsAppend(jvmArgs.split("\\s+"));
        }
        if (Boolean.getBoolean("jmh.quick")) {
            options.forks(0)
                    .warmupIterations(1)
                    .warmupTime(TimeValue.milliseconds(200))
                    .measurementIterations(1)
                    .measurementTime(TimeValue.milliseconds(200));
        }

        assertThat(new Runner(options.build()).run()).isNotEmpty();
        assertThat(result).exists().isNotEmptyFile();
    }
}

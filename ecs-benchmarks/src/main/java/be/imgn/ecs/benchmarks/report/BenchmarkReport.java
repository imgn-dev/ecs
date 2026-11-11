package be.imgn.ecs.benchmarks.report;

import be.imgn.ecs.benchmarks.spike.ComponentModelSpike;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.openjdk.jmh.profile.GCProfiler;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.CommandLineOptionException;
import org.openjdk.jmh.runner.options.CommandLineOptions;
import org.openjdk.jmh.runner.options.OptionsBuilder;

/**
 * Runs benchmarks through JMH's API, with {@code -prof gc}, and writes their report as Markdown.
 *
 * <p>Usage: {@code BenchmarkReport spike <output.md> [JMH options]}, where the JMH options (such as {@code -p
 * entities=10000}) refine the run.
 */
public final class BenchmarkReport {

    private static final String USAGE = "Usage: BenchmarkReport spike <output.md> [JMH options]";

    private BenchmarkReport() {}

    /**
     * Runs the report named by the first argument.
     *
     * @param args the report ({@code spike}), the Markdown file to write, then JMH options
     * @throws IllegalArgumentException if the arguments do not name a report and a file
     * @throws CommandLineOptionException if the JMH options are invalid
     * @throws RunnerException if JMH fails
     * @throws IOException if the file cannot be written
     */
    public static void main(String[] args) throws CommandLineOptionException, RunnerException, IOException {
        if (args.length < 2 || !args[0].equals("spike")) {
            throw new IllegalArgumentException(USAGE);
        }
        var output = Path.of(args[1]).toAbsolutePath();
        var jmh = new CommandLineOptions(Arrays.copyOfRange(args, 2, args.length));
        var options = new OptionsBuilder()
                .parent(jmh)
                .include(ComponentModelSpike.class.getName() + "\\.")
                .addProfiler(GCProfiler.class)
                .build();
        var results = new Runner(options).run();
        Files.createDirectories(output.getParent());
        Files.writeString(output, SpikeReport.render(results, Machine.current()));
    }
}

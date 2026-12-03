package be.imgn.ecs.benchmarks.report;

import be.imgn.ecs.benchmarks.spike.ComponentModelSpike;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.openjdk.jmh.profile.GCProfiler;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.CommandLineOptionException;
import org.openjdk.jmh.runner.options.CommandLineOptions;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

/// Runs benchmarks through JMH's API and writes their report as Markdown.
///
/// Usage: `BenchmarkReport <report> <output.md> [JMH options]`. The report is `spike` (the component-model spike,
/// with `-prof gc`) or `milestone-1` (the library benchmarks, without a profiler, rerunning once every cell whose
/// gated ratio misses its threshold by less than its error). The JMH options refine the run: `-p entities=100000`
/// restricts a parameter, and benchmark patterns select a subset of the report's benchmarks.
public final class BenchmarkReport {

    private static final String USAGE = "Usage: BenchmarkReport spike|milestone-1 <output.md> [JMH options]";

    private BenchmarkReport() {}

    /// Runs the report named by the first argument.
    ///
    /// @param args the report (`spike` or `milestone-1`), the Markdown file to write, then JMH options
    /// @throws IllegalArgumentException if the arguments do not name a report and a file
    /// @throws CommandLineOptionException if the JMH options are invalid
    /// @throws RunnerException if JMH fails
    /// @throws IOException if the file cannot be written
    public static void main(String[] args) throws CommandLineOptionException, RunnerException, IOException {
        if (args.length < 2 || !(args[0].equals("spike") || args[0].equals("milestone-1"))) {
            throw new IllegalArgumentException(USAGE);
        }
        var output = Path.of(args[1]).toAbsolutePath();
        var jmh = new CommandLineOptions(Arrays.copyOfRange(args, 2, args.length));
        var report = args[0].equals("spike") ? spike(jmh) : milestone1(jmh);
        Files.createDirectories(output.getParent());
        Files.writeString(output, report);
    }

    private static String spike(Options jmh) throws RunnerException {
        var options = new OptionsBuilder()
                .parent(jmh)
                .include(ComponentModelSpike.class.getName() + "\\.")
                .addProfiler(GCProfiler.class)
                .build();
        return SpikeReport.render(new Runner(options).run(), Machine.current());
    }

    private static String milestone1(Options jmh) throws RunnerException {
        var options = new OptionsBuilder().parent(jmh);
        if (jmh.getIncludes().isEmpty()) {
            options.include(LibraryReport.BENCHMARKS.stream()
                    .map(type -> "^" + Pattern.quote(type.getName()) + "\\.")
                    .collect(Collectors.joining("|")));
        }
        var first = Cell.of(new Runner(options.build()).run());
        var reruns = new HashMap<Cell, Map<String, Measurement>>();
        for (var cell : LibraryReport.toRerun(first)) {
            reruns.putAll(Cell.of(new Runner(rerun(jmh, cell)).run()));
        }
        return LibraryReport.render(first, reruns, Machine.current());
    }

    /// The options running one cell again: its class's methods at its parameters only.
    private static Options rerun(Options jmh, Cell cell) {
        var benchmark = "^" + Pattern.quote(cell.benchmark()) + "\\.";
        // The parent's patterns, if any, add to this builder's includes: excluding every other class keeps the cell.
        var options = new OptionsBuilder()
                .parent(jmh)
                .include(benchmark)
                .exclude("^(?!" + Pattern.quote(cell.benchmark()) + "\\.)")
                .param("entities", Integer.toString(cell.entities()));
        if (!cell.workload().isEmpty()) {
            options.param("workload", cell.workload());
        }
        return options.build();
    }
}

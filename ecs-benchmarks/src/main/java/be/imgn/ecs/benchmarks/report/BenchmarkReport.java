package be.imgn.ecs.benchmarks.report;

import be.imgn.ecs.benchmarks.spike.ComponentModelSpike;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.openjdk.jmh.annotations.Param;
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
/// with `-prof gc`), `milestone-1`, `milestone-2` or `milestone-3` (that milestone's library benchmarks, each later
/// milestone's with the earlier ones', without a profiler, rerunning once every cell whose gated ratio misses its
/// threshold by less than its error). The JMH options refine the run: `-p entities=100000` restricts a parameter, and
/// benchmark patterns select a subset of the report's benchmarks.
public final class BenchmarkReport {

    private static final int LATEST_MILESTONE = 3;

    private static final String USAGE =
            "Usage: BenchmarkReport spike|milestone-1|milestone-2|milestone-3 <output.md> [JMH options]";

    private BenchmarkReport() {}

    /// Runs the report named by the first argument.
    ///
    /// @param args the report (`spike`, `milestone-1`, `milestone-2` or `milestone-3`), the Markdown file to write,
    /// then JMH options
    /// @throws IllegalArgumentException if the arguments do not name a report and a file
    /// @throws CommandLineOptionException if the JMH options are invalid
    /// @throws RunnerException if JMH fails
    /// @throws IOException if the file cannot be written
    public static void main(String[] args) throws CommandLineOptionException, RunnerException, IOException {
        if (args.length < 2
                || !List.of("spike", "milestone-1", "milestone-2", "milestone-3")
                        .contains(args[0])) {
            throw new IllegalArgumentException(USAGE);
        }
        var output = Path.of(args[1]).toAbsolutePath();
        var jmh = new CommandLineOptions(Arrays.copyOfRange(args, 2, args.length));
        var report = switch (args[0]) {
            case "spike" -> spike(jmh);
            case "milestone-1" -> library(1, LibraryReport.MILESTONE_1, jmh);
            case "milestone-2" -> library(2, LibraryReport.MILESTONE_2, jmh);
            default -> library(LATEST_MILESTONE, LibraryReport.MILESTONE_3, jmh);
        };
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

    private static String library(int milestone, List<Class<?>> benchmarks, Options jmh) throws RunnerException {
        var options = new OptionsBuilder().parent(jmh);
        if (jmh.getIncludes().isEmpty()) {
            options.include(benchmarks.stream()
                    .map(type -> "^" + Pattern.quote(type.getName()) + "\\.")
                    .collect(Collectors.joining("|")));
        }
        var first = Cell.of(new Runner(options.build()).run());
        var reruns = new HashMap<Cell, Map<String, Measurement>>();
        for (var cell : LibraryReport.toRerun(first)) {
            reruns.putAll(Cell.of(new Runner(rerun(jmh, cell)).run()));
        }
        return LibraryReport.render(milestone, first, reruns, Machine.current());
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
        cell.workloadParameters(declaredParameters(cell.benchmark())).forEach(options::param);
        return options.build();
    }

    // The @Param fields of a benchmark class, by name.
    private static Set<String> declaredParameters(String benchmark) {
        try {
            return Arrays.stream(Class.forName(benchmark).getDeclaredFields())
                    .filter(field -> field.isAnnotationPresent(Param.class))
                    .map(Field::getName)
                    .collect(Collectors.toSet());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("No benchmark class " + benchmark, e);
        }
    }
}

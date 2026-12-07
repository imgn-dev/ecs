package be.imgn.ecs.benchmarks.parallel;

import org.openjdk.jmh.annotations.Fork;

/// [FalseSharingBenchmark] with the Parallel collector, which compacts the old generation in another order than G1.
@Fork(
        value = 1,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch", "-XX:+UseParallelGC"})
public class FalseSharingParallelGcBenchmark extends FalseSharingBenchmark {

    /// Creates the benchmark; called by JMH.
    public FalseSharingParallelGcBenchmark() {}
}

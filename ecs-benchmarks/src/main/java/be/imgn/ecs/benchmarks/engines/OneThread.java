package be.imgn.ecs.benchmarks.engines;

import org.openjdk.jmh.annotations.Threads;

/// [SeveralEnginesBenchmark] on one thread, each ticking an engine of its own.
@Threads(1)
public class OneThread extends SeveralEnginesBenchmark {

    /// Creates the benchmark; called by JMH.
    public OneThread() {}
}

package be.imgn.ecs.benchmarks.engines;

import org.openjdk.jmh.annotations.Threads;

/// [SeveralEnginesBenchmark] on two threads, each ticking an engine of its own.
@Threads(2)
public class TwoThreads extends SeveralEnginesBenchmark {

    /// Creates the benchmark; called by JMH.
    public TwoThreads() {}
}

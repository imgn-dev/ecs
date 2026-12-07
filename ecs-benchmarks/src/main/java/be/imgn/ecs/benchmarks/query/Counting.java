package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// A baseline of `QueryBenchmark`: a hand-written loop counting the near pairs it finds, as the hosts do.
abstract class Counting extends GeneratedSystem {
    private int near;

    Counting(SystemInfo info) {
        super(info, Harness.NO_HOST);
    }

    /// The near pairs counted so far.
    final int near() {
        return near;
    }

    final void count(int near) {
        this.near += near;
    }
}

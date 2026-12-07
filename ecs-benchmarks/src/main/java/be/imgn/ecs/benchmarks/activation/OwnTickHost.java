package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Standalone;
import be.imgn.inject.Singleton;

/// The host of `OwnTickBenchmark`: an empty no-entity system, standalone, and its twin alone in a group.
@Singleton
final class OwnTickHost {
    private int runs;

    @Standalone
    void idle() {
        runs++;
    }

    @OwnTickGroup
    void grouped() {
        runs++;
    }

    int runs() {
        return runs;
    }
}

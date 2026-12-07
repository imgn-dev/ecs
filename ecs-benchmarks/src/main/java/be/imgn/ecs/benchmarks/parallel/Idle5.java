package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Reads;

/// No-op 5 of `coordination`: a no-entity system declaring that it reads nothing, so it has no edge.
final class Idle5 {

    @Coordination
    @Reads({})
    void idle() {}
}

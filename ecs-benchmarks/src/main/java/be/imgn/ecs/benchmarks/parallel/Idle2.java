package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Reads;

/// No-op 2 of `coordination`: a no-entity system declaring that it reads nothing, so it has no edge.
final class Idle2 {

    @Coordination
    @Reads({})
    void idle() {}
}

package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Hit points, in the field shape: `CommandsBenchmark` decays them and respawns the entities they run out on.
@Component
public class Health {
    /// The hit points left.
    public int points;
}

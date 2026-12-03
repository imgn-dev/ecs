package be.imgn.ecs.tests;

import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Simulation;

/// The milestone's decay: every tick costs every entity a point of health. It runs before `Respawn`, by host binary
/// name.
public final class Decay {

    @Simulation
    void decay(Health health) {
        health.points--;
    }
}

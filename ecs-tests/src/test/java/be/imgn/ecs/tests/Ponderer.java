package be.imgn.ecs.tests;

import be.imgn.ecs.tests.components.Brain;

/// Counts the ticks of the active enemies, in a group without `bury`, so that the dead stay to show they are skipped.
public final class Ponderer {

    @Pondering
    @ActiveEnemy
    void ponder(Brain brain) {
        brain.state++;
    }
}

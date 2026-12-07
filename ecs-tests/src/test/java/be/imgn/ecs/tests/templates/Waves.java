package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// The milestone's `Waves`: ten goblins every five units of time, in the group `@Wave`.
public final class Waves {

    private final Enemies enemies;

    /// Creates the host.
    ///
    /// @param enemies the goblin recipe
    @Inject
    public Waves(Enemies enemies) {
        this.enemies = enemies;
    }

    @Wave
    @Interval(5f)
    void spawnWave(Commands commands, Store<Position> positions) {
        for (int i = 0; i < 10; i++) {
            enemies.goblin(commands, positions, i * 2f, 0f);
        }
    }
}

package be.imgn.ecs.docs.examples.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;

public class Waves {
    private final Enemies enemies;
    private final Position at;

    @Inject
    public Waves(Enemies enemies, World world) {
        this.enemies = enemies;
        at = world.newValue(Position.class);
    }

    @Wave
    void spawn(Commands commands, Store<Position> positions) {
        for (int i = 0; i < 10; i++) {
            long goblin = commands.spawn(enemies.goblin());
            at.x(i * 2);
            positions.add(commands, goblin, at);
        }
        commands.spawn(enemies.archer());
    }
}

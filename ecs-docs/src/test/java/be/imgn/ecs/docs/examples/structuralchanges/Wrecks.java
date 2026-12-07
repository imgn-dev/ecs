package be.imgn.ecs.docs.examples.structuralchanges;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;

public class Wrecks {
    private final Position at;

    @Inject
    public Wrecks(World world) {
        at = world.newValue(Position.class);
    }

    @Combat
    @Flush
    void leave(
            @Read Health health,
            @Read Position position,
            Commands commands,
            Store<Position> positions,
            Store<Wreck> wrecks) {
        if (health.points() <= 0) {
            long wreck = commands.create();
            at.x(position.x());
            at.y(position.y());
            positions.add(commands, wreck, at);
            wrecks.add(commands, wreck);
        }
    }
}

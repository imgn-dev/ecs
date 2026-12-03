package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Portal;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.inject.Inject;

/// The milestone's reinforcements: every portal lets one entity in per tick, and the flush right after makes it
/// exist for the systems after this one.
public final class Reinforcements {

    private final Position at;

    @Inject
    public Reinforcements(World world) {
        at = world.newValue(Position.class);
    }

    @Simulation
    @Flush
    void arrive(@Read Portal portal, Commands commands, Store<Position> positions) {
        at.x(portal.x());
        at.y(portal.y());
        positions.add(commands, commands.create(), at);
    }
}

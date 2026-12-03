package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Portal;
import be.imgn.ecs.tests.components.Position;

/// Lets one entity in per portal and tick, at the portal, with a flush right after (`Arrival`) or without
/// (`LateArrival`); it sorts before `Welcome`, by host binary name.
public final class Gate {

    // The user's own implementation of Position: the store copies it through its accessors.
    private final Spot at = new Spot();

    @Arrival
    @Flush
    void open(@Read Portal portal, Commands commands, Store<Position> positions) {
        admit(portal, commands, positions);
    }

    @LateArrival
    void openLater(@Read Portal portal, Commands commands, Store<Position> positions) {
        admit(portal, commands, positions);
    }

    private void admit(Portal portal, Commands commands, Store<Position> positions) {
        at.x(portal.x());
        at.y(portal.y());
        positions.add(commands, commands.create(), at);
    }
}

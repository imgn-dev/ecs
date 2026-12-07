package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Inject;

/// Two systems of `@Templating` that run the scripts a test sets on the logbook, each with its own buffer.
public final class Yard {

    private final Logbook logbook;

    /// Creates the host.
    ///
    /// @param logbook the logbook
    @Inject
    public Yard(Logbook logbook) {
        this.logbook = logbook;
    }

    @Templating
    @Writes(Logbook.class)
    void act(World world, Commands commands, Store<Station> stations, Store<Turret> turrets) {
        logbook.runAct(new Act(world, commands, stations, turrets));
    }

    @Templating
    @Writes(Logbook.class)
    void follow(World world, Commands commands, Store<Station> stations, Store<Turret> turrets) {
        logbook.runFollow(new Act(world, commands, stations, turrets));
    }
}

package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Inject;

/// Change-filtered systems of `@Templating`: turrets added and stations changed since each last ran.
public final class Sightings {

    private final Logbook logbook;

    /// Creates the host.
    ///
    /// @param logbook the logbook
    @Inject
    public Sightings(Logbook logbook) {
        this.logbook = logbook;
    }

    @Templating
    @Added(Turret.class)
    @Writes(Logbook.class)
    void fresh(@Read Turret turret, @EntityId long entity) {
        logbook.add("added " + entity + " " + turret.ammo);
    }

    @Templating
    @Changed(Station.class)
    @Writes(Logbook.class)
    void moved(@Read Station station, @EntityId long entity) {
        logbook.add("changed " + entity + " " + station.x());
    }
}

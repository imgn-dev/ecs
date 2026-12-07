package be.imgn.ecs.tests.templates;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.templates.components.Leash;
import be.imgn.ecs.tests.templates.components.Pin;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Inject;

/// Recording observers of turrets: their creations, the additions of each of their components, their removals and
/// their destructions, with the values the observers saw.
public final class Lookout {

    private final Logbook logbook;

    /// Creates the host.
    ///
    /// @param logbook the logbook
    @Inject
    public Lookout(Logbook logbook) {
        this.logbook = logbook;
    }

    @OnCreate
    void created(@Read Turret turret, @EntityId long entity) {
        logbook.add("create " + entity + " " + turret.ammo);
    }

    @OnAdd
    void armed(@Read Turret turret, @EntityId long entity, World world) {
        logbook.add("add Turret " + entity + " " + turret.ammo);
        logbook.runTurret(world);
    }

    @OnAdd
    void placed(@Read Station station, @EntityId long entity) {
        logbook.add("add Station " + entity + " " + station.x());
    }

    @OnAdd
    void leashed(@Read Leash leash, @EntityId long entity) {
        logbook.add("add Leash " + entity + " " + leash.target);
    }

    @OnAdd
    void pinned(@Read Pin pin, @EntityId long entity) {
        logbook.add("add Pin " + entity + " " + pin.target);
    }

    @OnRemove
    void disarmed(@Read Turret turret, @EntityId long entity) {
        logbook.add("remove Turret " + entity + " " + turret.ammo);
    }

    @OnDestroy
    @With(Turret.class)
    void scrapped(@EntityId long entity) {
        logbook.add("destroy " + entity);
    }
}

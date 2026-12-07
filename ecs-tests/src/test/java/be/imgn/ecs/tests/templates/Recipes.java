package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// A parameterized recipe: a turret template with a default station, overwritten per spawn.
@Singleton
public final class Recipes {

    private final Template turret;
    private final Station station;

    /// Creates the recipes, building the template before engine build.
    ///
    /// @param world the world
    @Inject
    public Recipes(World world) {
        var value = new Turret();
        value.ammo = 5;
        turret =
                world.template().with(value).with(world.newValue(Station.class)).build();
        station = world.newValue(Station.class);
    }

    /// Returns the turret template.
    ///
    /// @return the template
    public Template turret() {
        return turret;
    }

    /// Records a turret at (x, 0) into a buffer.
    ///
    /// @param commands the buffer
    /// @param stations a store of stations
    /// @param x the x coordinate
    /// @return the spawned entity's provisional handle
    public long turret(Commands commands, Store<Station> stations, float x) {
        long entity = commands.spawn(turret);
        station.x(x);
        station.y(0f);
        stations.add(commands, entity, station);
        return entity;
    }

    /// Spawns a turret at (x, 0) between ticks.
    ///
    /// @param world the world
    /// @param stations a store of stations
    /// @param x the x coordinate
    /// @return the spawned entity
    public long turret(World world, Store<Station> stations, float x) {
        long entity = world.spawn(turret);
        station.x(x);
        station.y(0f);
        stations.add(entity, station);
        return entity;
    }
}

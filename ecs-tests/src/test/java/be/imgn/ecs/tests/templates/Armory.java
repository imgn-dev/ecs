package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Added;
import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.templates.components.Hull;
import be.imgn.ecs.tests.templates.components.Turret;
import be.imgn.inject.Inject;

/// The milestone's `Armory`: every hull added gets a turret, spawned from a template without `ChildOf`, whose parent is
/// added per spawn.
public final class Armory {

    private final Template turret;
    private final ChildOf mount = new ChildOf();

    /// Creates the host, building its template before engine build.
    ///
    /// @param world the world
    @Inject
    public Armory(World world) {
        var value = new Turret();
        value.ammo = 12;
        turret = world.template().with(value).build();
    }

    @Templating
    @Added(Hull.class)
    void arm(@EntityId long carrier, Commands commands, Store<ChildOf> parents) {
        long entity = commands.spawn(turret);
        mount.parent = carrier;
        parents.add(commands, entity, mount);
    }
}

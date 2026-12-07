package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Speck;
import be.imgn.ecs.benchmarks.components.SpeckFields;
import be.imgn.ecs.benchmarks.components.Vigor;
import be.imgn.ecs.benchmarks.components.VigorFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// `ObserverHost`'s churn over `Speck` and `Vigor`, which no observer observes: a host of its own, so an engine can be
/// built from its contribution alone, with no observer at all.
@Singleton
final class QuietHost {
    private final Speck speck;
    private final Vigor vigor;
    private final SpeckFields speckFields = new SpeckFields();
    private final VigorFields vigorFields = new VigorFields();
    private int tick;

    @Inject
    QuietHost(World world) {
        speck = world.newValue(Speck.class);
        vigor = world.newValue(Vigor.class);
    }

    /// Starts the next tick, which `expire` reads.
    void advance() {
        tick++;
    }

    @Groups.QuietAccessor
    void expire(
            @Read Vigor current, @EntityId long entity, Commands commands, Store<Speck> specks, Store<Vigor> vigors) {
        if (current.expires() == tick) {
            commands.destroy(entity);
            var fresh = commands.create();
            speck.x(tick);
            speck.y(-tick);
            vigor.expires(tick + ObserverHost.LIFETIME);
            vigor.scale(1);
            specks.add(commands, fresh, speck);
            vigors.add(commands, fresh, vigor);
        }
    }

    @Groups.QuietField
    void expireFields(
            @Read VigorFields current,
            @EntityId long entity,
            Commands commands,
            Store<SpeckFields> specks,
            Store<VigorFields> vigors) {
        if (current.expires == tick) {
            commands.destroy(entity);
            var fresh = commands.create();
            speckFields.x = tick;
            speckFields.y = -tick;
            vigorFields.expires = tick + ObserverHost.LIFETIME;
            vigorFields.scale = 1;
            specks.add(commands, fresh, speckFields);
            vigors.add(commands, fresh, vigorFields);
        }
    }
}

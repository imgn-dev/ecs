package be.imgn.ecs.tests;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Temperature;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Nests two pooled loops over one query, reading one store at both cursors: it counts the pairs of entities, and
/// those where the first is colder than the second.
@Singleton
public final class Pairs {

    private final Temperature first;
    private final Temperature second;
    private int pairs;
    private int ordered;

    @Inject
    public Pairs(World world) {
        first = world.newValue(Temperature.class);
        second = world.newValue(Temperature.class);
    }

    int pairs() {
        return pairs;
    }

    int ordered() {
        return ordered;
    }

    @Pairing
    void pair(@Read Hitbox hitbox, @With(Temperature.class) Query bodies, @Read Store<Temperature> temperatures) {
        for (var a = bodies.cursor(); a.next(); ) {
            temperatures.read(a, first);
            for (var b = bodies.cursor(); b.next(); ) {
                temperatures.read(b, second);
                pairs++;
                if (first.celsius() < second.celsius()) {
                    ordered++;
                }
            }
        }
    }
}

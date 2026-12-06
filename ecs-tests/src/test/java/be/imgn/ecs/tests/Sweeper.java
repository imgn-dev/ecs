package be.imgn.ecs.tests;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Temperature;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Leaves its query's pooled loop at the first entity on every call: the pool is reset after each call, so nothing
/// leaks.
@Singleton
public final class Sweeper {

    private int found;

    @Inject
    public Sweeper() {}

    int found() {
        return found;
    }

    @Sweeping
    void sweep(@Read Temperature temperature, @With(Hitbox.class) Query reachable) {
        for (var cursor = reachable.cursor(); cursor.next(); ) {
            found++;
            break;
        }
    }
}

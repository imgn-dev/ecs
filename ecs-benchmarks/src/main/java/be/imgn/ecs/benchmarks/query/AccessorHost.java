package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Scanner;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The accessor-shape host: both patterns, counting the near pairs. A singleton, so the benchmark reads the count the
/// systems keep.
@Singleton
final class AccessorHost {
    private final Position first;
    private final Position second;
    private int near;

    @Inject
    AccessorHost(World world) {
        first = world.newValue(Position.class);
        second = world.newValue(Position.class);
    }

    int near() {
        return near;
    }

    @QueryScanAccessor
    void scan(@Read Position position, @With(Position.class) Query bodies, @Read Store<Position> positions) {
        var x = position.x();
        var y = position.y();
        var near = 0;
        for (var cursor = bodies.cursor(); cursor.next(); ) {
            positions.read(cursor, first);
            if (Geometry.near(x, y, first.x(), first.y())) {
                near++;
            }
        }
        this.near += near;
    }

    @QueryPairsAccessor
    @With(Scanner.class)
    void pairs(@With(Position.class) Query bodies, @Read Store<Position> positions) {
        var near = 0;
        for (var a = bodies.cursor(); a.next(); ) {
            for (var b = bodies.cursor(); b.next(); ) {
                positions.read(a, first);
                positions.read(b, second);
                if (Geometry.near(first.x(), first.y(), second.x(), second.y())) {
                    near++;
                }
            }
        }
        this.near += near;
    }
}

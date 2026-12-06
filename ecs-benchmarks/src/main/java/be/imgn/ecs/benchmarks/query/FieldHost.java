package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Scanner;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The field-shape host: both patterns, counting the near pairs. A singleton, so the benchmark reads the count the
/// systems keep.
@Singleton
final class FieldHost {
    private final PositionFields first;
    private final PositionFields second;
    private int near;

    @Inject
    FieldHost(World world) {
        first = world.newValue(PositionFields.class);
        second = world.newValue(PositionFields.class);
    }

    int near() {
        return near;
    }

    @QueryScanField
    void scan(
            @Read PositionFields position,
            @With(PositionFields.class) Query bodies,
            @Read Store<PositionFields> positions) {
        var x = position.x;
        var y = position.y;
        var near = 0;
        for (var cursor = bodies.cursor(); cursor.next(); ) {
            positions.read(cursor, first);
            if (Geometry.near(x, y, first.x, first.y)) {
                near++;
            }
        }
        this.near += near;
    }

    @QueryPairsField
    @With(Scanner.class)
    void pairs(@With(PositionFields.class) Query bodies, @Read Store<PositionFields> positions) {
        var near = 0;
        for (var a = bodies.cursor(); a.next(); ) {
            for (var b = bodies.cursor(); b.next(); ) {
                positions.read(a, first);
                positions.read(b, second);
                if (Geometry.near(first.x, first.y, second.x, second.y)) {
                    near++;
                }
            }
        }
        this.near += near;
    }
}

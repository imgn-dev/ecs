package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.spi.SystemInfo;

/// `accessorBaseline` of `pairs`: the generated loop over the one scanner, and for it two nested loops over the
/// bodies' tables, the columns of both tables held in locals and both rows copied into the scratch values through
/// their setters.
final class AccessorPairsBaseline extends Counting {
    private final Bodies bodies;
    private final int position;
    private final Position first;
    private final Position second;

    AccessorPairsBaseline(SystemInfo info, Bodies bodies, int position, Position first, Position second) {
        super(info);
        this.bodies = bodies;
        this.position = position;
        this.first = first;
        this.second = second;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            for (int row = 0; row < n; row++) {
                pairs();
            }
        }
    }

    private void pairs() {
        var near = 0;
        var tables = bodies.tables();
        var count = bodies.count();
        for (int a = 0; a < count; a++) {
            var tableA = tables[a];
            int na = tableA.size();
            var columnA = tableA.column(position);
            var xa = tableA.floats(columnA);
            var ya = tableA.floats(columnA + 1);
            for (int ra = 0; ra < na; ra++) {
                for (int b = 0; b < count; b++) {
                    var tableB = tables[b];
                    int nb = tableB.size();
                    var columnB = tableB.column(position);
                    var xb = tableB.floats(columnB);
                    var yb = tableB.floats(columnB + 1);
                    for (int rb = 0; rb < nb; rb++) {
                        first.x(xa[ra]);
                        first.y(ya[ra]);
                        second.x(xb[rb]);
                        second.y(yb[rb]);
                        if (Geometry.near(first.x(), first.y(), second.x(), second.y())) {
                            near++;
                        }
                    }
                }
            }
        }
        count(near);
    }
}

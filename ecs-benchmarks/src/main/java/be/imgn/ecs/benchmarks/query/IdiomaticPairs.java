package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline` of `pairs`: for the one scanner, two nested loops indexing the accessor-shape bodies' columns
/// directly.
final class IdiomaticPairs extends Counting {
    private final Bodies bodies;
    private final int position;

    IdiomaticPairs(SystemInfo info, Bodies bodies, int position) {
        super(info);
        this.bodies = bodies;
        this.position = position;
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
                        if (Geometry.near(xa[ra], ya[ra], xb[rb], yb[rb])) {
                            near++;
                        }
                    }
                }
            }
        }
        count(near);
    }
}

package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `idiomaticBaseline` of `MIXED`: the update indexing the accessor shape's columns directly.
final class IdiomaticMixedBaseline extends GeneratedSystem {
    // Columns of Mixed in layout order (by member name); the references (kind, name) are not touched.
    private static final int ACTIVE = 0;
    private static final int COUNT = 1;
    private static final int ENERGY = 2;
    private static final int GLYPH = 3;
    private static final int LEVEL = 5;
    private static final int RANK = 7;
    private static final int SPEED = 8;
    private static final int TICKS = 9;

    private final int mixed;

    IdiomaticMixedBaseline(SystemInfo info, int mixed) {
        super(info, Harness.NO_HOST);
        this.mixed = mixed;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            int n = table.size();
            if (n == 0) {
                continue;
            }
            var first = table.column(mixed);
            var actives = table.booleans(first + ACTIVE);
            var counts = table.ints(first + COUNT);
            var energies = table.doubles(first + ENERGY);
            var glyphs = table.chars(first + GLYPH);
            var levels = table.bytes(first + LEVEL);
            var ranks = table.shorts(first + RANK);
            var speeds = table.floats(first + SPEED);
            var ticks = table.longs(first + TICKS);
            for (int row = 0; row < n; row++) {
                actives[row] = !actives[row];
                counts[row]++;
                energies[row] += delta;
                glyphs[row]++;
                levels[row]++;
                ranks[row]++;
                speeds[row] += delta;
                ticks[row]++;
            }
        }
    }
}

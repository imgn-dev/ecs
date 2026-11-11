package be.imgn.ecs.benchmarks.spike;

import org.openjdk.jmh.annotations.CompilerControl;

/**
 * The idiomatic loop of W4: the arrays indexed directly by a per-row method that is never inlined, as the large system
 * body of the other shapes is not. W4's one table is untracked.
 */
final class IdiomaticLargeMoveSystem extends SpikeSystem {
    private final StampCounter counter;
    private final SpikeTable[] tables;

    IdiomaticLargeMoveSystem(StampCounter counter, SpikeTable[] tables) {
        this.counter = counter;
        this.tables = tables;
    }

    @Override
    void run(float delta) {
        counter.advance();
        for (int t = 0, count = tables.length; t < count; t++) {
            var table = tables[t];
            var n = table.size();
            if (n == 0) {
                continue;
            }
            var px = table.floats(Layout.X);
            var py = table.floats(Layout.Y);
            var vx = table.floats(Layout.DX);
            var vy = table.floats(Layout.DY);
            for (var row = 0; row < n; row++) {
                move(px, py, vx, vy, row, delta);
            }
        }
    }

    @CompilerControl(CompilerControl.Mode.DONT_INLINE)
    private static void move(float[] px, float[] py, float[] vx, float[] vy, int row, float delta) {
        px[row] += vx[row] * delta;
        py[row] += vy[row] * delta;
    }
}

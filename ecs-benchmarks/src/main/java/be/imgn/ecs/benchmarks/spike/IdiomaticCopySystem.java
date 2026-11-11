package be.imgn.ecs.benchmarks.spike;

/** The idiomatic loop of W2: only the read field's array is touched. W2's one table is untracked. */
final class IdiomaticCopySystem extends SpikeSystem {
    private final StampCounter counter;
    private final SpikeTable[] tables;

    IdiomaticCopySystem(StampCounter counter, SpikeTable[] tables) {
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
            var value = table.floats(Layout.VALUE);
            var read = table.floats(Layout.WIDE + Layout.READ_FIELD);
            for (var row = 0; row < n; row++) {
                value[row] += read[row];
            }
        }
    }
}

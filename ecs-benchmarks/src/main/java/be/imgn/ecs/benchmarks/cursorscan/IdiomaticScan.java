package be.imgn.ecs.benchmarks.cursorscan;

/// `idiomaticBaseline`: the accessor shape's scan over the hand-written storage with direct row indexes, each toggle
/// decided by the table being scanned; the toggles applied after the scan.
final class IdiomaticScan extends Toggling {
    private final ScanStorage storage;

    IdiomaticScan(ScanStorage storage) {
        this.storage = storage;
    }

    @Override
    void run() {
        var sum = 0.0;
        var countdown = countdown();
        for (var table = ScanStorage.PLAIN; table <= ScanStorage.FROZEN; table++) {
            int n = storage.size(table);
            var entities = storage.entities(table);
            var celsius = storage.celsius(table);
            for (int row = 0; row < n; row++) {
                sum += celsius[row];
                if (--countdown == 0) {
                    countdown = PERIOD;
                    storage.toggle(entities[row], table == ScanStorage.FROZEN);
                }
            }
        }
        storage.apply();
        scanned(sum);
    }
}

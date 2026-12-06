package be.imgn.ecs.benchmarks.cursorscan;

import be.imgn.ecs.benchmarks.components.Temperature;

/// `accessorBaseline`: the same scan over the hand-written storage, each table's columns fetched once and each row
/// copied into the scratch value through its setter, each toggle decided through the entity's record; the toggles
/// applied after the scan.
final class AccessorScanBaseline extends Toggling {
    private final ScanStorage storage;
    private final Temperature temperature;

    AccessorScanBaseline(ScanStorage storage, Temperature temperature) {
        this.storage = storage;
        this.temperature = temperature;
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
                temperature.celsius(celsius[row]);
                sum += temperature.celsius();
                if (--countdown == 0) {
                    countdown = PERIOD;
                    var entity = entities[row];
                    storage.toggle(entity, storage.frozen(entity));
                }
            }
        }
        storage.apply();
        scanned(sum);
    }
}

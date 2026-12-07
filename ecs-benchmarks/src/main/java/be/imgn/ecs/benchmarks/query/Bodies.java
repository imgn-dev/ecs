package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;

/// The tables of one shape's bodies, matched by the engine as the query's are, for the baselines' inner loops; never
/// run.
final class Bodies extends GeneratedSystem {

    Bodies(SystemInfo info) {
        super(info, Harness.NO_HOST);
    }

    Table[] tables() {
        return tables;
    }

    int count() {
        return tableCount;
    }

    @Override
    public void run(float delta) {
        throw new UnsupportedOperationException("Bodies only collects tables");
    }
}

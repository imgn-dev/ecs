package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;

/// Every table holding a position, which is every table holding an entity in the benchmark, for building the
/// hand-written query; never run.
final class AllTables extends GeneratedSystem {

    AllTables(SystemInfo info) {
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
        throw new UnsupportedOperationException("AllTables only collects tables");
    }
}

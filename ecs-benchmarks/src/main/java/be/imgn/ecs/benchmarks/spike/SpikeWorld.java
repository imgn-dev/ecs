package be.imgn.ecs.benchmarks.spike;

/** The tables of one workload, and the system of each shape over them. */
final class SpikeWorld {
    /** The handle of an entity of generation 1 is {@code 1L << 32 | index}. */
    private static final long GENERATION_ONE = 1L << Integer.SIZE;

    /** One entity in this many does not move, so tracked writes see unchanged rows too. */
    private static final int STILL_EVERY = 4;

    private static final float SLOW = 0.5f;

    private final Workload workload;
    private final SpikeTable[] tables;
    private final StampCounter counter = new StampCounter();

    private SpikeWorld(Workload workload, SpikeTable[] tables) {
        this.workload = workload;
        this.tables = tables;
    }

    /** Creates the tables of a workload over {@code entities} entities in total, filled deterministically. */
    static SpikeWorld create(Workload workload, int entities) {
        var tables = switch (workload) {
            case W1, W4 -> new SpikeTable[] {new SpikeTable(entities, Layout.MOVE_COLUMNS, false)};
            case W2 -> new SpikeTable[] {new SpikeTable(entities, Layout.COPY_COLUMNS, false)};
            case W3 ->
                new SpikeTable[] {
                    new SpikeTable(entities / 2, Layout.MOVE_COLUMNS, false),
                    new SpikeTable(entities - entities / 2, Layout.MOVE_COLUMNS, true)
                };
        };
        var index = 0;
        for (var table : tables) {
            for (var row = 0; row < table.size(); row++, index++) {
                table.entities()[row] = GENERATION_ONE | index;
                if (workload == Workload.W2) {
                    fillCopy(table, row, index);
                } else {
                    fillMove(table, row, index);
                }
            }
        }
        return new SpikeWorld(workload, tables);
    }

    SpikeTable[] tables() {
        return tables;
    }

    SpikeSystem flyweight() {
        var host = new FlyweightHost();
        return switch (workload) {
            case W1, W3 -> new FlyweightMoveSystem(host, counter, tables);
            case W2 -> new FlyweightCopySystem(host, counter, tables);
            case W4 -> new FlyweightLargeMoveSystem(host, counter, tables);
        };
    }

    SpikeSystem accessor() {
        var host = new AccessorHost();
        return switch (workload) {
            case W1, W3 -> new AccessorMoveSystem(host, counter, tables);
            case W2 -> new AccessorCopySystem(host, counter, tables);
            case W4 -> new AccessorLargeMoveSystem(host, counter, tables);
        };
    }

    SpikeSystem idiomatic() {
        return switch (workload) {
            case W1, W3 -> new IdiomaticMoveSystem(counter, tables);
            case W2 -> new IdiomaticCopySystem(counter, tables);
            case W4 -> new IdiomaticLargeMoveSystem(counter, tables);
        };
    }

    private static void fillMove(SpikeTable table, int row, int index) {
        var moving = index % STILL_EVERY != 0;
        table.floats(Layout.X)[row] = index;
        table.floats(Layout.Y)[row] = -index;
        table.floats(Layout.DX)[row] = moving ? 1 : 0;
        table.floats(Layout.DY)[row] = moving ? SLOW : 0;
    }

    private static void fillCopy(SpikeTable table, int row, int index) {
        for (var column = 0; column < table.columnCount(); column++) {
            table.floats(column)[row] = index + column;
        }
    }
}

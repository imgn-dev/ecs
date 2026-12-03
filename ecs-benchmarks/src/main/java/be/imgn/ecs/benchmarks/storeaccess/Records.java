package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.spi.Table;
import java.util.Arrays;

/// The baselines' hand-written entity records of a set of engine tables, laid out as the engine's: generation,
/// table and row per entity index. The benchmark changes no structure, so they stay true once built.
final class Records {
    private final Table[] tables;
    private final int[] generations;
    private final int[] tableOf;
    private final int[] rows;
    private final int issued;

    /// Records every entity of the first `count` tables.
    Records(Table[] tables, int count) {
        this.tables = Arrays.copyOf(tables, count);
        var issued = 0;
        for (var table : this.tables) {
            for (var row = 0; row < table.size(); row++) {
                issued = Math.max(issued, (int) table.entities()[row] + 1);
            }
        }
        this.issued = issued;
        generations = new int[issued];
        tableOf = new int[issued];
        rows = new int[issued];
        Arrays.fill(tableOf, -1);
        for (var t = 0; t < count; t++) {
            var entities = tables[t].entities();
            for (var row = 0; row < tables[t].size(); row++) {
                var index = (int) entities[row];
                generations[index] = (int) (entities[row] >>> Integer.SIZE);
                tableOf[index] = t;
                rows[index] = row;
            }
        }
    }

    /// Decodes and checks a handle, as the engine's `locate` does: the table in the high 32 bits of the result, the
    /// row in the low ones.
    long locate(long entity) {
        if (entity < 0) {
            throw new IllegalArgumentException("Entity " + entity + " is a provisional handle");
        }
        var index = (int) entity;
        if (index < 0
                || index >= issued
                || tableOf[index] < 0
                || generations[index] != (int) (entity >>> Integer.SIZE)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
        return (long) tableOf[index] << Integer.SIZE | rows[index];
    }

    Table table(int table) {
        return tables[table];
    }
}

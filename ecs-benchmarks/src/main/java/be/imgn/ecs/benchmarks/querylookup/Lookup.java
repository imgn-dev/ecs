package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.spi.Table;
import java.util.Arrays;

/// The hand-written query of the baselines, laid out as the engine's: the matching tables, the entity records
/// (generation and table per index) and one flag per table id.
final class Lookup {
    private static final int NONE = -1;

    private final Table[] matching;
    private final int matchingCount;
    private final int[] generations;
    private final int[] tables;
    private final int issued;
    private final boolean[] matches;

    /// Records every entity of the tables, and which tables match.
    ///
    /// @param all every table of the world
    /// @param count the number of tables
    /// @param components the ids of the components a matching table holds
    Lookup(Table[] all, int count, int... components) {
        var issued = 0;
        var maxTable = 0;
        for (var t = 0; t < count; t++) {
            maxTable = Math.max(maxTable, all[t].id());
            var entities = all[t].entities();
            for (var row = 0; row < all[t].size(); row++) {
                issued = Math.max(issued, (int) entities[row] + 1);
            }
        }
        this.issued = issued;
        generations = new int[issued];
        tables = new int[issued];
        Arrays.fill(tables, NONE);
        matches = new boolean[maxTable + 1];
        var matching = new Table[count];
        var matchingCount = 0;
        for (var t = 0; t < count; t++) {
            var table = all[t];
            var matched = Arrays.stream(components).allMatch(table::contains);
            matches[table.id()] = matched;
            if (matched) {
                matching[matchingCount++] = table;
            }
            var entities = table.entities();
            for (var row = 0; row < table.size(); row++) {
                var index = (int) entities[row];
                generations[index] = (int) (entities[row] >>> Integer.SIZE);
                tables[index] = table.id();
            }
        }
        this.matching = matching;
        this.matchingCount = matchingCount;
    }

    /// The number of matching entities: the sum of the matching tables' sizes.
    int count() {
        var count = 0;
        for (var t = 0; t < matchingCount; t++) {
            count += matching[t].size();
        }
        return count;
    }

    /// Tells whether an entity matches, as the engine does: the handle decoded, its record checked alive and its
    /// table's flag read.
    boolean contains(long entity) {
        if (entity < 0) {
            throw new IllegalArgumentException("Entity " + entity + " is a provisional handle");
        }
        var index = (int) entity;
        return index >= 0
                && index < issued
                && tables[index] >= 0
                && generations[index] == (int) (entity >>> Integer.SIZE)
                && matches[tables[index]];
    }

    Table[] matching() {
        return matching;
    }

    int matchingCount() {
        return matchingCount;
    }

    int[] generations() {
        return generations;
    }

    int[] tables() {
        return tables;
    }

    int issued() {
        return issued;
    }

    boolean[] matches() {
        return matches;
    }
}

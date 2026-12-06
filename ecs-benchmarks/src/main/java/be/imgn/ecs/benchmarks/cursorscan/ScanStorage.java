package be.imgn.ecs.benchmarks.cursorscan;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/// The baselines' hand-written storage of one shape, laid out as the engine's: entity records (generation, table and
/// row per index), and two tables, without and with `Frozen`, each holding the entities and the temperature column.
/// Rows are dense: a move appends to the target table, then fills the source row with the source's last one. The
/// toggles of a scan are recorded, then applied after it, in record order.
final class ScanStorage {

    /// The table without `Frozen`.
    static final int PLAIN = 0;

    /// The table with `Frozen`.
    static final int FROZEN = 1;

    private static final int TABLES = 2;
    private static final int INITIAL_CAPACITY = 16;

    private final int first;
    private final int[] generations;
    private final int[] tables;
    private final int[] rows;
    private final long[][] entities = new long[TABLES][];
    private final float[][] celsius = new float[TABLES][];
    private final int[] sizes = new int[TABLES];
    private long[] toggles = new long[INITIAL_CAPACITY];
    private int[] targets = new int[INITIAL_CAPACITY];
    private int toggleCount;

    /// Creates the entities of indexes `first` to `first + count - 1`, generation 1, as the world issues them, with
    /// their temperatures, all in the plain table.
    ScanStorage(int first, float[] temperatures) {
        this.first = first;
        var count = temperatures.length;
        generations = new int[count];
        tables = new int[count];
        rows = new int[count];
        for (var table = 0; table < TABLES; table++) {
            entities[table] = new long[INITIAL_CAPACITY];
            celsius[table] = new float[INITIAL_CAPACITY];
        }
        for (var i = 0; i < count; i++) {
            generations[i] = 1;
            var entity = 1L << Integer.SIZE | (first + i);
            var row = append(PLAIN, entity);
            celsius[PLAIN][row] = temperatures[i];
            tables[i] = PLAIN;
            rows[i] = row;
        }
    }

    int size(int table) {
        return sizes[table];
    }

    long[] entities(int table) {
        return entities[table];
    }

    float[] celsius(int table) {
        return celsius[table];
    }

    /// Tells whether a live entity has `Frozen`, through its record, as `Store.has` does.
    boolean frozen(long entity) {
        var index = (int) entity - first;
        if (index < 0 || index >= tables.length || generations[index] != (int) (entity >>> Integer.SIZE)) {
            throw new IllegalArgumentException("Entity " + entity + " is not alive");
        }
        return tables[index] == FROZEN;
    }

    /// Records a toggle of `Frozen`, applied by the next [#apply()]: a removal if the entity has it, else an add.
    void toggle(long entity, boolean frozen) {
        if (toggleCount == toggles.length) {
            toggles = Arrays.copyOf(toggles, toggleCount * 2);
            targets = Arrays.copyOf(targets, toggleCount * 2);
        }
        targets[toggleCount] = frozen ? PLAIN : FROZEN;
        toggles[toggleCount++] = entity;
    }

    /// Applies the recorded toggles in record order: each entity moved to its target table.
    void apply() {
        for (var i = 0; i < toggleCount; i++) {
            var entity = toggles[i];
            var index = (int) entity - first;
            var source = tables[index];
            var target = targets[i];
            var row = rows[index];
            var targetRow = append(target, entity);
            celsius[target][targetRow] = celsius[source][row];
            var last = --sizes[source];
            if (row != last) {
                var moved = entities[source][last];
                entities[source][row] = moved;
                celsius[source][row] = celsius[source][last];
                rows[(int) moved - first] = row;
            }
            entities[source][last] = 0L;
            tables[index] = target;
            rows[index] = targetRow;
        }
        toggleCount = 0;
    }

    /// The entities in scan order, plain table first, each with its tag and temperature.
    List<String> rows() {
        var rows = new ArrayList<String>();
        for (var table = 0; table < TABLES; table++) {
            for (var row = 0; row < sizes[table]; row++) {
                rows.add(row(entities[table][row], table == FROZEN, celsius[table][row]));
            }
        }
        return rows;
    }

    /// One entity's row, as the equivalence test compares them.
    static String row(long entity, boolean frozen, float celsius) {
        return String.format(Locale.ROOT, "%d %s %s", entity, frozen ? "frozen" : "plain", celsius);
    }

    private int append(int table, long entity) {
        var size = sizes[table];
        if (size == entities[table].length) {
            entities[table] = Arrays.copyOf(entities[table], size * 2);
            celsius[table] = Arrays.copyOf(celsius[table], size * 2);
        }
        entities[table][size] = entity;
        sizes[table] = size + 1;
        return size;
    }
}

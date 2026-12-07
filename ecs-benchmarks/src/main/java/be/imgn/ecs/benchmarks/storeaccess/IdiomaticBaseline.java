package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.storeaccess.AccessorHost.PULL;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import java.util.HashMap;

/// `idiomaticBaseline`: `follow` over the accessor shape's one table, each target a row index into the same arrays
/// instead of a handle.

final class IdiomaticBaseline extends GeneratedSystem {
    private final int position;
    private final int target;
    private int[] targetRows = new int[0];

    IdiomaticBaseline(SystemInfo info, int position, int target) {
        super(info, Harness.NO_HOST);
        this.position = position;
        this.target = target;
    }

    /// Turns the target handles of the one matched table into its row indexes, once the table is filled.
    void index() {
        if (tableCount != 1) {
            throw new IllegalStateException("The idiomatic baseline reads a single table, not " + tableCount);
        }
        var table = tables[0];
        var n = table.size();
        var rowOf = new HashMap<Long, Integer>();
        for (var row = 0; row < n; row++) {
            rowOf.put(table.entities()[row], row);
        }
        var targets = table.longs(table.column(target));
        targetRows = new int[n];
        for (var row = 0; row < n; row++) {
            targetRows[row] = requireNonNull(rowOf.get(targets[row]), "a target outside the table");
        }
    }

    @Override
    public void run(float delta) {
        var table = tables[0];
        int n = table.size();
        var p = table.column(position);
        var x = table.floats(p);
        var y = table.floats(p + 1);
        var targets = targetRows;
        for (int row = 0; row < n; row++) {
            var other = targets[row];
            x[row] += (x[other] - x[row]) * PULL;
            y[row] += (y[other] - y[row]) * PULL;
        }
    }
}

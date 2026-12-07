package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.benchmarks.components.$Life$$Component;
import be.imgn.ecs.benchmarks.components.$Mote$$Component;
import be.imgn.ecs.benchmarks.components.$Partner$$Component;
import be.imgn.ecs.benchmarks.components.$Speck$$Component;
import be.imgn.ecs.spi.Table;

/// `ObserverBenchmark`'s idiomatic baselines, over the accessor shape's layout: the observers' bodies inlined over the
/// columns, indexed directly.
final class IdiomaticHand extends Hand {

    IdiomaticHand(ObserverHost host, int loop) {
        super(
                host,
                new HandWorld(
                        new $Mote$$Component(),
                        new $Life$$Component(),
                        new $Partner$$Component(),
                        new $Speck$$Component()),
                loop);
    }

    @Override
    void fill(Table table, int row, float x, float y, int expires) {
        var first = table.column(MOTE);
        table.floats(first)[row] = x;
        table.floats(first + 1)[row] = y;
        var lifetime = table.column(LIFE);
        if (lifetime >= 0) {
            table.ints(lifetime)[row] = expires;
            table.floats(lifetime + 1)[row] = 1;
        }
    }

    @Override
    void link(Table table, int row, long companion) {
        table.longs(table.column(PARTNER))[row] = companion;
    }

    @Override
    void fillSpeck(Table table, int row, float x) {
        var first = table.column(SPECK);
        table.floats(first)[row] = x;
        table.floats(first + 1)[row] = -x;
    }

    @Override
    void died(Table captured) {
        var x = captured.floats(captured.column(MOTE));
        var entities = captured.entities();
        var sum = 0.0;
        for (int row = 0, n = captured.size(); row < n; row++) {
            sum += x[row] + entities[row];
        }
        host().add(sum);
    }

    @Override
    void unlink(Table captured, long[] into) {
        var others = captured.longs(captured.column(PARTNER));
        System.arraycopy(others, 0, into, 0, captured.size());
    }

    @Override
    void scale(Table table, long[] created, int count) {
        var scale = table.floats(table.column(LIFE) + 1);
        for (var k = 0; k < count; k++) {
            scale[world().rowOf(created[k])] *= 2;
        }
    }
}

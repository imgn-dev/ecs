package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.benchmarks.components.$Life$$Component;
import be.imgn.ecs.benchmarks.components.$Life$$Impl;
import be.imgn.ecs.benchmarks.components.$Mote$$Component;
import be.imgn.ecs.benchmarks.components.$Mote$$Impl;
import be.imgn.ecs.benchmarks.components.$Partner$$Component;
import be.imgn.ecs.benchmarks.components.$Partner$$Impl;
import be.imgn.ecs.benchmarks.components.$Speck$$Component;
import be.imgn.ecs.spi.Table;

/// `ObserverBenchmark`'s accessor-shape baselines: the user methods called with the generated views.
final class AccessorHand extends Hand {
    private final $Mote$$Impl mote = new $Mote$$Impl();
    private final $Life$$Impl life = new $Life$$Impl();
    private final $Partner$$Impl partner = new $Partner$$Impl();

    AccessorHand(ObserverHost host, int loop) {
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
        mote.$attach(captured, captured.column(MOTE));
        var entities = captured.entities();
        for (int row = 0, n = captured.size(); row < n; row++) {
            mote.$row(row);
            host().died(mote, entities[row]);
        }
    }

    @Override
    void unlink(Table captured, long[] into) {
        partner.$attach(captured, captured.column(PARTNER));
        for (int row = 0, n = captured.size(); row < n; row++) {
            partner.$row(row);
            into[row] = partner.other();
        }
    }

    @Override
    void scale(Table table, long[] created, int count) {
        life.$attach(table, table.column(LIFE));
        for (var k = 0; k < count; k++) {
            life.$row(world().rowOf(created[k]));
            host().scale(life);
        }
    }
}

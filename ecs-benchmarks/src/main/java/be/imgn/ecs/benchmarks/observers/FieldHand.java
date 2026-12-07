package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.benchmarks.HandWorld;
import be.imgn.ecs.benchmarks.components.$LifeFields$$Component;
import be.imgn.ecs.benchmarks.components.$LifeFields$$Impl;
import be.imgn.ecs.benchmarks.components.$MoteFields$$Component;
import be.imgn.ecs.benchmarks.components.$MoteFields$$Impl;
import be.imgn.ecs.benchmarks.components.$PartnerFields$$Component;
import be.imgn.ecs.benchmarks.components.$PartnerFields$$Impl;
import be.imgn.ecs.benchmarks.components.$SpeckFields$$Component;
import be.imgn.ecs.spi.Table;

/// `ObserverBenchmark`'s field-shape baselines: the user methods called with the generated views, loaded before each
/// call and, for a written component, stored after it.
final class FieldHand extends Hand {
    private final $MoteFields$$Impl mote = new $MoteFields$$Impl();
    private final $LifeFields$$Impl life = new $LifeFields$$Impl();
    private final $PartnerFields$$Impl partner = new $PartnerFields$$Impl();

    FieldHand(ObserverHost host, int loop) {
        super(
                host,
                new HandWorld(
                        new $MoteFields$$Component(),
                        new $LifeFields$$Component(),
                        new $PartnerFields$$Component(),
                        new $SpeckFields$$Component()),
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
            mote.$load();
            host().diedFields(mote, entities[row]);
        }
    }

    @Override
    void unlink(Table captured, long[] into) {
        partner.$attach(captured, captured.column(PARTNER));
        for (int row = 0, n = captured.size(); row < n; row++) {
            partner.$row(row);
            partner.$load();
            into[row] = partner.other;
        }
    }

    @Override
    void scale(Table table, long[] created, int count) {
        life.$attach(table, table.column(LIFE));
        for (var k = 0; k < count; k++) {
            life.$row(world().rowOf(created[k]));
            life.$load();
            host().scaleFields(life);
            life.$store();
        }
    }
}

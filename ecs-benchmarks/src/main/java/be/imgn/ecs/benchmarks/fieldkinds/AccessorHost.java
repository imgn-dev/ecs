package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Mixed;
import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.Wide;

/// The accessor-shape host of both workloads.
final class AccessorHost {

    @MixedAccessor
    void update(Mixed mixed, @Delta float delta) {
        mixed.active(!mixed.active());
        mixed.count(mixed.count() + 1);
        mixed.energy(mixed.energy() + delta);
        mixed.glyph((char) (mixed.glyph() + 1));
        mixed.level((byte) (mixed.level() + 1));
        mixed.rank((short) (mixed.rank() + 1));
        mixed.speed(mixed.speed() + delta);
        mixed.ticks(mixed.ticks() + 1);
    }

    @WideAccessor
    void copy(One out, @Read Wide wide) {
        out.value(out.value() + wide.f03());
    }
}

package be.imgn.ecs.benchmarks.fieldkinds;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.MixedFields;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.WideFields;

/// The field-shape host of both workloads.
final class FieldHost {

    @MixedField
    void update(MixedFields mixed, @Delta float delta) {
        mixed.active = !mixed.active;
        mixed.count++;
        mixed.energy += delta;
        mixed.glyph++;
        mixed.level++;
        mixed.rank++;
        mixed.speed += delta;
        mixed.ticks++;
    }

    @WideField
    void copy(OneFields out, @Read WideFields wide) {
        out.value += wide.f03;
    }
}

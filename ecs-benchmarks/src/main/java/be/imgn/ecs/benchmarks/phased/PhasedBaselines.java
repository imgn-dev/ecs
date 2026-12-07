package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.ArrayList;
import java.util.List;

/// Contributes the baselines of `PhasedGroupBenchmark`, so the engine matches its tables to them as to the generated
/// systems. The loops run in the group's defined order: in each phase, the accessor-shape and field-shape systems
/// alternate, as the constraints interleave them, with the counters where their keys and constraints place them.
@IntoSet(SystemContribution.class)
final class PhasedBaselines extends SystemContribution {
    private final Baselines baselines;
    private final Ticks ticks;

    @Inject
    PhasedBaselines(Baselines baselines, Ticks ticks) {
        this.baselines = baselines;
        this.ticks = ticks;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var accessor = ids(context, Position.class, Velocity.class, One.class, Target.class);
        var field = ids(context, PositionFields.class, VelocityFields.class, OneFields.class, TargetFields.class);
        var loops = new ArrayList<GeneratedSystem>();
        interleave(
                loops,
                PreAccessorLoops.create(new PreAccessor(), accessor),
                PreFieldLoops.create(new PreField(), field));
        loops.add(TickSteps.countPre(ticks));
        loops.add(TickSteps.countUpdate(ticks));
        interleave(
                loops,
                UpdateAccessorLoops.create(new UpdateAccessor(), accessor),
                UpdateFieldLoops.create(new UpdateField(), field));
        interleave(
                loops,
                PostAccessorLoops.create(new PostAccessor(), accessor),
                PostFieldLoops.create(new PostField(), field));
        loops.add(TickSteps.countPost(ticks));
        var idiomatic = new IdiomaticBaseline(
                baseline(
                        IdiomaticBaseline.class.getName(),
                        "run",
                        Position.class.getName(),
                        Velocity.class.getName(),
                        One.class.getName(),
                        Target.class.getName(),
                        PositionFields.class.getName(),
                        VelocityFields.class.getName(),
                        OneFields.class.getName(),
                        TargetFields.class.getName()),
                ticks,
                accessor,
                field);
        var array = loops.toArray(GeneratedSystem[]::new);
        baselines.set(array, idiomatic);
        var all = new GeneratedSystem[array.length + 1];
        System.arraycopy(array, 0, all, 0, array.length);
        all[array.length] = idiomatic;
        return all;
    }

    private static int[] ids(EngineContext context, Class<?>... components) {
        var ids = new int[components.length];
        for (var i = 0; i < components.length; i++) {
            ids[i] = context.componentId(components[i].getName());
        }
        return ids;
    }

    private static void interleave(List<GeneratedSystem> loops, GeneratedSystem[] accessor, GeneratedSystem[] field) {
        for (var i = 0; i < accessor.length; i++) {
            loops.add(accessor[i]);
            loops.add(field[i]);
        }
    }
}

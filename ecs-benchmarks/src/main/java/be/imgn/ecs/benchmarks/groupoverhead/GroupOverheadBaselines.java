package be.imgn.ecs.benchmarks.groupoverhead;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.ArrayList;
import java.util.List;

/// Contributes the baselines of `GroupOverheadBenchmark`, so the engine matches its tables to them as to the
/// generated systems.
@IntoSet(SystemContribution.class)
final class GroupOverheadBaselines extends SystemContribution {
    private final Baselines baselines;

    @Inject
    GroupOverheadBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = context.componentId(Position.class.getName());
        var velocity = context.componentId(Velocity.class.getName());
        var loops = new ArrayList<GeneratedSystem>();
        loops.addAll(List.of(GroupLoops0.create(new GroupHost0(), position, velocity)));
        loops.addAll(List.of(GroupLoops1.create(new GroupHost1(), position, velocity)));
        loops.addAll(List.of(GroupLoops2.create(new GroupHost2(), position, velocity)));
        loops.addAll(List.of(GroupLoops3.create(new GroupHost3(), position, velocity)));
        loops.addAll(List.of(GroupLoops4.create(new GroupHost4(), position, velocity)));
        loops.addAll(List.of(GroupLoops5.create(new GroupHost5(), position, velocity)));
        loops.addAll(List.of(GroupLoops6.create(new GroupHost6(), position, velocity)));
        loops.addAll(List.of(GroupLoops7.create(new GroupHost7(), position, velocity)));
        var idiomatic = new IdiomaticBaseline(
                baseline(IdiomaticBaseline.class.getName(), "run", Position.class.getName(), Velocity.class.getName()),
                position,
                velocity);
        baselines.set(loops.toArray(GeneratedSystem[]::new), idiomatic);
        loops.add(idiomatic);
        return loops.toArray(GeneratedSystem[]::new);
    }
}

package be.imgn.ecs.benchmarks.groupoverhead;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.ArrayList;
import java.util.List;

/// Contributes the `with` loops of `EmptyCommandsBenchmark`, so the engine matches its tables to them as to the
/// generated systems; its `without` loops are `GroupOverheadBenchmark`'s.
@IntoSet(SystemContribution.class)
final class EmptyCommandsBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    EmptyCommandsBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var members = new ArrayList<MemberInfo>();
        members.addAll(EmptyCommandsLoops0.infos());
        members.addAll(EmptyCommandsLoops1.infos());
        members.addAll(EmptyCommandsLoops2.infos());
        members.addAll(EmptyCommandsLoops3.infos());
        members.addAll(EmptyCommandsLoops4.infos());
        members.addAll(EmptyCommandsLoops5.infos());
        members.addAll(EmptyCommandsLoops6.infos());
        members.addAll(EmptyCommandsLoops7.infos());
        return members;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = context.componentId(Position.class.getName());
        var velocity = context.componentId(Velocity.class.getName());
        var loops = new ArrayList<GeneratedSystem>();
        loops.addAll(List.of(EmptyCommandsLoops0.create(new EmptyCommandsHost0(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops1.create(new EmptyCommandsHost1(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops2.create(new EmptyCommandsHost2(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops3.create(new EmptyCommandsHost3(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops4.create(new EmptyCommandsHost4(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops5.create(new EmptyCommandsHost5(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops6.create(new EmptyCommandsHost6(), context, position, velocity)));
        loops.addAll(List.of(EmptyCommandsLoops7.create(new EmptyCommandsHost7(), context, position, velocity)));
        var systems = loops.toArray(GeneratedSystem[]::new);
        baselines.emptyCommandsLoops(systems);
        return systems;
    }
}

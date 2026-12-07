package be.imgn.ecs.benchmarks.query;

import static be.imgn.ecs.benchmarks.Harness.BASELINE_GROUP;
import static be.imgn.ecs.benchmarks.Harness.baseline;
import static be.imgn.ecs.benchmarks.Harness.intern;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Scanner;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `QueryBenchmark`: `scan`'s matched against the bodies of their shape, `pairs`' against
/// the scanner, each with the tables of its shape's bodies.
@IntoSet(SystemContribution.class)
final class QueryBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    QueryBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var position = Position.class.getName();
        var positionFields = PositionFields.class.getName();
        return List.of(
                baseline(Bodies.class.getName(), "accessor", position),
                baseline(Bodies.class.getName(), "field", positionFields),
                baseline(AccessorScanBaseline.class.getName(), "scan", position),
                baseline(FieldScanBaseline.class.getName(), "scan", positionFields),
                baseline(IdiomaticScan.class.getName(), "scan", position),
                scanner(AccessorPairsBaseline.class.getName()),
                scanner(FieldPairsBaseline.class.getName()),
                scanner(IdiomaticPairs.class.getName()));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var world = context.world();
        var position = Position.class.getName();
        var positionFields = PositionFields.class.getName();
        var bodies = new Bodies(baseline(Bodies.class.getName(), "accessor", position));
        var fieldBodies = new Bodies(baseline(Bodies.class.getName(), "field", positionFields));
        var positionId = context.componentId(position);
        var positionFieldsId = context.componentId(positionFields);
        var accessorScan = new AccessorScanBaseline(
                baseline(AccessorScanBaseline.class.getName(), "scan", position),
                bodies,
                positionId,
                world.newValue(Position.class));
        var fieldScan = new FieldScanBaseline(
                baseline(FieldScanBaseline.class.getName(), "scan", positionFields),
                fieldBodies,
                positionFieldsId,
                world.newValue(PositionFields.class));
        var idiomaticScan =
                new IdiomaticScan(baseline(IdiomaticScan.class.getName(), "scan", position), bodies, positionId);
        var accessorPairs = new AccessorPairsBaseline(
                scanner(AccessorPairsBaseline.class.getName()),
                bodies,
                positionId,
                world.newValue(Position.class),
                world.newValue(Position.class));
        var fieldPairs = new FieldPairsBaseline(
                scanner(FieldPairsBaseline.class.getName()),
                fieldBodies,
                positionFieldsId,
                world.newValue(PositionFields.class),
                world.newValue(PositionFields.class));
        var idiomaticPairs = new IdiomaticPairs(scanner(IdiomaticPairs.class.getName()), bodies, positionId);
        baselines.set(Pattern.SCAN, accessorScan, fieldScan, idiomaticScan);
        baselines.set(Pattern.PAIRS, accessorPairs, fieldPairs, idiomaticPairs);
        return new GeneratedSystem[] {
            bodies, fieldBodies, accessorScan, fieldScan, idiomaticScan, accessorPairs, fieldPairs, idiomaticPairs
        };
    }

    // A pairs baseline: a system without component parameters matching the scanner.
    private static SystemInfo scanner(String host) {
        return intern(new SystemInfo(host, "pairs", 0, BASELINE_GROUP)
                .withAspect(new String[] {Scanner.class.getName()}, new String[0], new String[0]));
    }
}

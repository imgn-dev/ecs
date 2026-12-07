package be.imgn.ecs.benchmarks.fieldkinds;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Mixed;
import be.imgn.ecs.benchmarks.components.MixedFields;
import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.Wide;
import be.imgn.ecs.benchmarks.components.WideFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `FieldKindsBenchmark`, so the engine matches its tables to them as to the generated
/// systems.
@IntoSet(SystemContribution.class)
final class FieldKindsBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    FieldKindsBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var mixed = Mixed.class.getName();
        var one = One.class.getName();
        var wide = Wide.class.getName();
        var accessorHost = AccessorHost.class.getName();
        var fieldHost = FieldHost.class.getName();
        return List.of(
                baseline(accessorHost, "update", mixed),
                baseline(fieldHost, "update", MixedFields.class.getName()),
                baseline(IdiomaticMixedBaseline.class.getName(), "run", mixed),
                baseline(accessorHost, "copy", one, wide),
                baseline(fieldHost, "copy", OneFields.class.getName(), WideFields.class.getName()),
                baseline(IdiomaticWideBaseline.class.getName(), "run", one, wide));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var mixed = Mixed.class.getName();
        var mixedFields = MixedFields.class.getName();
        var one = One.class.getName();
        var wide = Wide.class.getName();
        var oneFields = OneFields.class.getName();
        var wideFields = WideFields.class.getName();
        var accessorHost = AccessorHost.class.getName();
        var fieldHost = FieldHost.class.getName();
        var mixedAccessor = new AccessorMixedBaseline(
                baseline(accessorHost, "update", mixed), new AccessorHost(), context.componentId(mixed));
        var mixedField = new FieldMixedBaseline(
                baseline(fieldHost, "update", mixedFields), new FieldHost(), context.componentId(mixedFields));
        var mixedIdiomatic = new IdiomaticMixedBaseline(
                baseline(IdiomaticMixedBaseline.class.getName(), "run", mixed), context.componentId(mixed));
        var wideAccessor = new AccessorWideBaseline(
                baseline(accessorHost, "copy", one, wide),
                new AccessorHost(),
                context.componentId(one),
                context.componentId(wide));
        var wideField = new FieldWideBaseline(
                baseline(fieldHost, "copy", oneFields, wideFields),
                new FieldHost(),
                context.componentId(oneFields),
                context.componentId(wideFields));
        var wideIdiomatic = new IdiomaticWideBaseline(
                baseline(IdiomaticWideBaseline.class.getName(), "run", one, wide),
                context.componentId(one),
                context.componentId(wide));
        baselines.mixed(mixedAccessor, mixedField, mixedIdiomatic);
        baselines.wide(wideAccessor, wideField, wideIdiomatic);
        return new GeneratedSystem[] {mixedAccessor, mixedField, mixedIdiomatic, wideAccessor, wideField, wideIdiomatic
        };
    }
}

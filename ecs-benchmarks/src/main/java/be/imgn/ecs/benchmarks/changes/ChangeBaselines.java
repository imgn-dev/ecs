package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.benchmarks.components.Drift;
import be.imgn.ecs.benchmarks.components.DriftFields;
import be.imgn.ecs.benchmarks.components.Fresh;
import be.imgn.ecs.benchmarks.components.Glide;
import be.imgn.ecs.benchmarks.components.GlideFields;
import be.imgn.ecs.benchmarks.components.Spot;
import be.imgn.ecs.benchmarks.components.SpotFields;
import be.imgn.ecs.benchmarks.components.Vitality;
import be.imgn.ecs.benchmarks.components.VitalityFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import be.imgn.inject.Provider;
import java.util.ArrayList;
import java.util.List;

/// Contributes the hand-written loops of `ChangeDetectionBenchmark`, each in its own group of [BaselineGroups], so the
/// engine matches its tables to them as to the generated systems and ticks them as it ticks systems.
@IntoSet(SystemContribution.class)
final class ChangeBaselines extends SystemContribution {
    private final Provider<ChangeHost> host;
    private final List<GeneratedSystem> created = new ArrayList<>();

    @Inject
    ChangeBaselines(Provider<ChangeHost> host) {
        this.host = host;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        created.clear();
        writers(context);
        readers(context, host.get());
        return created.toArray(GeneratedSystem[]::new);
    }

    private void writers(EngineContext context) {
        var spot = id(context, Spot.class);
        var spotFields = id(context, SpotFields.class);
        var drift = id(context, Drift.class);
        var driftFields = id(context, DriftFields.class);
        var glide = id(context, Glide.class);
        var glideFields = id(context, GlideFields.class);
        add(new Loops.TrackedAccessor(
                info(BaselineGroups.TrackedAccessor.class, Spot.class, Drift.class), spot, drift));
        add(new Loops.TrackedField(
                info(BaselineGroups.TrackedField.class, SpotFields.class, DriftFields.class), spotFields, driftFields));
        add(new Loops.TrackedIdiomatic(
                info(BaselineGroups.TrackedIdiomatic.class, Spot.class, Drift.class), spot, drift));
        add(new Loops.UntrackedAccessor(
                info(BaselineGroups.UntrackedAccessor.class, Glide.class, Drift.class), glide, drift));
        add(new Loops.UntrackedField(
                info(BaselineGroups.UntrackedField.class, GlideFields.class, DriftFields.class),
                glideFields,
                driftFields));
        add(new Loops.UntrackedIdiomatic(
                info(BaselineGroups.UntrackedIdiomatic.class, Glide.class, Drift.class), glide, drift));
    }

    private void readers(EngineContext context, ChangeHost host) {
        var spot = id(context, Spot.class);
        var spotFields = id(context, SpotFields.class);
        var fresh = id(context, Fresh.class);
        add(new Loops.FilteredAccessor(
                info(BaselineGroups.ChangedAccessor.class, Spot.class), host, spot, spot, false));
        add(new Loops.FilteredField(
                info(BaselineGroups.ChangedField.class, SpotFields.class), host, spotFields, spotFields, false));
        add(new Loops.FilteredIdiomatic(
                info(BaselineGroups.ChangedIdiomatic.class, Spot.class), host, spot, spot, false));
        add(new Loops.FilteredAccessor(
                info(BaselineGroups.AddedAccessor.class, Spot.class, Fresh.class), host, spot, fresh, true));
        add(new Loops.FilteredField(
                info(BaselineGroups.AddedField.class, SpotFields.class, Fresh.class), host, spotFields, fresh, true));
        add(new Loops.FilteredIdiomatic(
                info(BaselineGroups.AddedIdiomatic.class, Spot.class, Fresh.class), host, spot, fresh, true));
        add(new Loops.StoreWriter(
                info(BaselineGroups.StoreAccessor.class, Vitality.class), host, id(context, Vitality.class), false));
        add(new Loops.StoreWriter(
                info(BaselineGroups.StoreField.class, VitalityFields.class),
                host,
                id(context, VitalityFields.class),
                true));
    }

    private void add(GeneratedSystem loop) {
        created.add(loop);
    }

    private static int id(EngineContext context, Class<?> component) {
        return context.componentId(component.getName());
    }

    // The metadata of the next loop: its own group, a distinct method name and index per loop of this contribution.
    private SystemInfo info(Class<?> group, Class<?>... components) {
        var index = created.size();
        var names = new String[components.length];
        for (var i = 0; i < components.length; i++) {
            names[i] = components[i].getName();
        }
        return new SystemInfo(ChangeBaselines.class.getName(), "loop" + index, index, group.getName(), false, names);
    }
}

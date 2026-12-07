package be.imgn.ecs.benchmarks.changes;

import static be.imgn.ecs.benchmarks.Harness.intern;

import be.imgn.ecs.benchmarks.BaselineContribution;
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
import be.imgn.ecs.spi.MemberInfo;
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
final class ChangeBaselines extends BaselineContribution {
    private final Provider<ChangeHost> host;
    private final List<GeneratedSystem> created = new ArrayList<>();

    @Inject
    ChangeBaselines(Provider<ChangeHost> host) {
        this.host = host;
    }

    @Override
    public List<MemberInfo> members() {
        var members = new ArrayList<MemberInfo>();
        members.add(info(members.size(), BaselineGroups.TrackedAccessor.class, Spot.class, Drift.class));
        members.add(info(members.size(), BaselineGroups.TrackedField.class, SpotFields.class, DriftFields.class));
        members.add(info(members.size(), BaselineGroups.TrackedIdiomatic.class, Spot.class, Drift.class));
        members.add(info(members.size(), BaselineGroups.UntrackedAccessor.class, Glide.class, Drift.class));
        members.add(info(members.size(), BaselineGroups.UntrackedField.class, GlideFields.class, DriftFields.class));
        members.add(info(members.size(), BaselineGroups.UntrackedIdiomatic.class, Glide.class, Drift.class));
        members.add(info(members.size(), BaselineGroups.ChangedAccessor.class, Spot.class));
        members.add(info(members.size(), BaselineGroups.ChangedField.class, SpotFields.class));
        members.add(info(members.size(), BaselineGroups.ChangedIdiomatic.class, Spot.class));
        members.add(info(members.size(), BaselineGroups.AddedAccessor.class, Spot.class, Fresh.class));
        members.add(info(members.size(), BaselineGroups.AddedField.class, SpotFields.class, Fresh.class));
        members.add(info(members.size(), BaselineGroups.AddedIdiomatic.class, Spot.class, Fresh.class));
        members.add(info(members.size(), BaselineGroups.StoreAccessor.class, Vitality.class));
        members.add(info(members.size(), BaselineGroups.StoreField.class, VitalityFields.class));
        return members;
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
                info(created.size(), BaselineGroups.TrackedAccessor.class, Spot.class, Drift.class), spot, drift));
        add(new Loops.TrackedField(
                info(created.size(), BaselineGroups.TrackedField.class, SpotFields.class, DriftFields.class),
                spotFields,
                driftFields));
        add(new Loops.TrackedIdiomatic(
                info(created.size(), BaselineGroups.TrackedIdiomatic.class, Spot.class, Drift.class), spot, drift));
        add(new Loops.UntrackedAccessor(
                info(created.size(), BaselineGroups.UntrackedAccessor.class, Glide.class, Drift.class), glide, drift));
        add(new Loops.UntrackedField(
                info(created.size(), BaselineGroups.UntrackedField.class, GlideFields.class, DriftFields.class),
                glideFields,
                driftFields));
        add(new Loops.UntrackedIdiomatic(
                info(created.size(), BaselineGroups.UntrackedIdiomatic.class, Glide.class, Drift.class), glide, drift));
    }

    private void readers(EngineContext context, ChangeHost host) {
        var spot = id(context, Spot.class);
        var spotFields = id(context, SpotFields.class);
        var fresh = id(context, Fresh.class);
        add(new Loops.FilteredAccessor(
                info(created.size(), BaselineGroups.ChangedAccessor.class, Spot.class), host, spot, spot, false));
        add(new Loops.FilteredField(
                info(created.size(), BaselineGroups.ChangedField.class, SpotFields.class),
                host,
                spotFields,
                spotFields,
                false));
        add(new Loops.FilteredIdiomatic(
                info(created.size(), BaselineGroups.ChangedIdiomatic.class, Spot.class), host, spot, spot, false));
        add(new Loops.FilteredAccessor(
                info(created.size(), BaselineGroups.AddedAccessor.class, Spot.class, Fresh.class),
                host,
                spot,
                fresh,
                true));
        add(new Loops.FilteredField(
                info(created.size(), BaselineGroups.AddedField.class, SpotFields.class, Fresh.class),
                host,
                spotFields,
                fresh,
                true));
        add(new Loops.FilteredIdiomatic(
                info(created.size(), BaselineGroups.AddedIdiomatic.class, Spot.class, Fresh.class),
                host,
                spot,
                fresh,
                true));
        add(new Loops.StoreWriter(
                info(created.size(), BaselineGroups.StoreAccessor.class, Vitality.class),
                host,
                id(context, Vitality.class),
                false));
        add(new Loops.StoreWriter(
                info(created.size(), BaselineGroups.StoreField.class, VitalityFields.class),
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

    // The metadata of a loop: its own group, a distinct method name and index per loop of this contribution.
    private static SystemInfo info(int index, Class<?> group, Class<?>... components) {
        var names = new String[components.length];
        for (var i = 0; i < components.length; i++) {
            names[i] = components[i].getName();
        }
        return intern(
                new SystemInfo(ChangeBaselines.class.getName(), "loop" + index, index, group.getName(), false, names));
    }
}

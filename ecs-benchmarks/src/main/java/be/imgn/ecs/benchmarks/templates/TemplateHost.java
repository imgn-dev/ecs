package be.imgn.ecs.benchmarks.templates;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Flying;
import be.imgn.ecs.benchmarks.components.Hostile;
import be.imgn.ecs.benchmarks.components.Look;
import be.imgn.ecs.benchmarks.components.LookFields;
import be.imgn.ecs.benchmarks.components.Pace;
import be.imgn.ecs.benchmarks.components.PaceFields;
import be.imgn.ecs.benchmarks.components.Place;
import be.imgn.ecs.benchmarks.components.PlaceFields;
import be.imgn.ecs.benchmarks.components.Stake;
import be.imgn.ecs.benchmarks.components.StakeFields;
import be.imgn.ecs.benchmarks.components.Vital;
import be.imgn.ecs.benchmarks.components.VitalFields;
import be.imgn.ecs.benchmarks.components.Ward;
import be.imgn.ecs.benchmarks.components.WardFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The systems and observers of `TemplateBenchmark`: each tick, `cull` destroys the entities spawned [#LIFETIME] ticks
/// ago, recognized by the ordinate of their position, and `spawn` spawns [#SPAWNS] from the template, each with its
/// own position (its index and the tick); `build` makes the same entities with a create and six adds; `ward` (`@OnAdd`)
/// writes back the observed hit points.
@Singleton
final class TemplateHost {

    /// The entities spawned per tick.
    static final int SPAWNS = 1_000;

    /// The ticks an entity lives.
    static final int LIFETIME = 100;

    /// The hit points every template holds.
    static final int POINTS = 100;

    /// The image of every template.
    static final String IMAGE = "ship";

    private final Place place;
    private final Pace pace;
    private final Vital vital;
    private final Look look;
    private final Stake stake;
    private final PlaceFields placeFields = new PlaceFields();
    private final PaceFields paceFields = new PaceFields();
    private final VitalFields vitalFields = new VitalFields();
    private final LookFields lookFields = new LookFields();
    private final StakeFields stakeFields = new StakeFields();
    private final Template template;
    private final Template fieldTemplate;
    private final Template observed;
    private final Template fieldObserved;
    private int tick;

    @Inject
    TemplateHost(World world) {
        place = world.newValue(Place.class);
        pace = world.newValue(Pace.class);
        vital = world.newValue(Vital.class);
        look = world.newValue(Look.class);
        stake = world.newValue(Stake.class);
        pace.dx(1);
        vital.points(POINTS);
        look.image(IMAGE);
        paceFields.dx = 1;
        vitalFields.points = POINTS;
        lookFields.image = IMAGE;
        var ward = world.newValue(Ward.class);
        ward.points(POINTS);
        var wardFields = new WardFields();
        wardFields.points = POINTS;
        template = world.template()
                .with(place)
                .with(pace)
                .with(vital)
                .with(look)
                .tag(Hostile.class)
                .tag(Flying.class)
                .build();
        fieldTemplate = world.template()
                .with(placeFields)
                .with(paceFields)
                .with(vitalFields)
                .with(lookFields)
                .tag(Hostile.class)
                .tag(Flying.class)
                .build();
        observed = world.template()
                .with(stake)
                .with(pace)
                .with(ward)
                .with(look)
                .tag(Hostile.class)
                .tag(Flying.class)
                .build();
        fieldObserved = world.template()
                .with(stakeFields)
                .with(paceFields)
                .with(wardFields)
                .with(lookFields)
                .tag(Hostile.class)
                .tag(Flying.class)
                .build();
    }

    /// Starts the next tick, which `cull` and `spawn` read.
    void advance() {
        tick++;
    }

    int tick() {
        return tick;
    }

    /// The template of a case and shape.
    Template template(boolean observed, boolean fields) {
        return observed ? fields ? fieldObserved : this.observed : fields ? fieldTemplate : template;
    }

    /// Whether an entity spawned at `born` is destroyed at `tick`.
    static boolean expired(float born, int tick) {
        return (int) born == tick - LIFETIME;
    }

    @Groups.SpawnAccessor
    void cull(@Read Place current, @EntityId long entity, Commands commands) {
        if (expired(current.y(), tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.SpawnAccessor
    void spawn(Commands commands, Store<Place> places) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.spawn(template);
            place.x(k);
            place.y(tick);
            places.add(commands, entity, place);
        }
    }

    @Groups.SpawnField
    void cullFields(@Read PlaceFields current, @EntityId long entity, Commands commands) {
        if (expired(current.y, tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.SpawnField
    void spawnFields(Commands commands, Store<PlaceFields> places) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.spawn(fieldTemplate);
            placeFields.x = k;
            placeFields.y = tick;
            places.add(commands, entity, placeFields);
        }
    }

    @Groups.AddsAccessor
    void cullBuilt(@Read Place current, @EntityId long entity, Commands commands) {
        if (expired(current.y(), tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.AddsAccessor
    void build(
            Commands commands,
            Store<Place> places,
            Store<Pace> paces,
            Store<Vital> vitals,
            Store<Look> looks,
            Store<Hostile> hostiles,
            Store<Flying> flyers) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.create();
            place.x(k);
            place.y(tick);
            places.add(commands, entity, place);
            paces.add(commands, entity, pace);
            vitals.add(commands, entity, vital);
            looks.add(commands, entity, look);
            hostiles.add(commands, entity);
            flyers.add(commands, entity);
        }
    }

    @Groups.AddsField
    void cullBuiltFields(@Read PlaceFields current, @EntityId long entity, Commands commands) {
        if (expired(current.y, tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.AddsField
    void buildFields(
            Commands commands,
            Store<PlaceFields> places,
            Store<PaceFields> paces,
            Store<VitalFields> vitals,
            Store<LookFields> looks,
            Store<Hostile> hostiles,
            Store<Flying> flyers) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.create();
            placeFields.x = k;
            placeFields.y = tick;
            places.add(commands, entity, placeFields);
            paces.add(commands, entity, paceFields);
            vitals.add(commands, entity, vitalFields);
            looks.add(commands, entity, lookFields);
            hostiles.add(commands, entity);
            flyers.add(commands, entity);
        }
    }

    @Groups.ObservedAccessor
    void cullObserved(@Read Stake current, @EntityId long entity, Commands commands) {
        if (expired(current.y(), tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.ObservedAccessor
    void spawnObserved(Commands commands, Store<Stake> stakes) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.spawn(observed);
            stake.x(k);
            stake.y(tick);
            stakes.add(commands, entity, stake);
        }
    }

    @Groups.ObservedField
    void cullObservedFields(@Read StakeFields current, @EntityId long entity, Commands commands) {
        if (expired(current.y, tick)) {
            commands.destroy(entity);
        }
    }

    @Groups.ObservedField
    void spawnObservedFields(Commands commands, Store<StakeFields> stakes) {
        for (var k = 0; k < SPAWNS; k++) {
            var entity = commands.spawn(fieldObserved);
            stakeFields.x = k;
            stakeFields.y = tick;
            stakes.add(commands, entity, stakeFields);
        }
    }

    @OnAdd
    void ward(Ward ward) {
        ward.points(ward.points() + 1);
    }

    @OnAdd
    void wardFields(WardFields ward) {
        ward.points++;
    }

    // Never ticked: they make Stake and StakeFields tracked in every engine of this module.
    @Groups.Untick
    @Changed(Stake.class)
    void trackStakes() {}

    @Groups.Untick
    @Changed(StakeFields.class)
    void trackStakeFields() {}
}

package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.$ChildOf$$Component;
import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.ValueDescriptor;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.activation.$Beacon$$Systems;
import be.imgn.ecs.tests.activation.$Lamp$$Systems;
import be.imgn.ecs.tests.activation.$Operator$$Systems;
import be.imgn.ecs.tests.activation.$Pulse$$Systems;
import be.imgn.ecs.tests.activation.$ShuffleA$$Systems;
import be.imgn.ecs.tests.activation.$ShuffleB$$Systems;
import be.imgn.ecs.tests.activation.$ShuffleC$$Systems;
import be.imgn.ecs.tests.changes.$Arrivals$$Systems;
import be.imgn.ecs.tests.changes.$Broadphase$$Systems;
import be.imgn.ecs.tests.changes.$Clerk$$Systems;
import be.imgn.ecs.tests.changes.$Combos$$Systems;
import be.imgn.ecs.tests.changes.$Fragility$$Systems;
import be.imgn.ecs.tests.changes.$Gust$$Value;
import be.imgn.ecs.tests.changes.$HealthBars$$Systems;
import be.imgn.ecs.tests.changes.$Hunting$$Systems;
import be.imgn.ecs.tests.changes.$Injuries$$Systems;
import be.imgn.ecs.tests.changes.$Lookers$$Systems;
import be.imgn.ecs.tests.changes.$Mirror$$Systems;
import be.imgn.ecs.tests.changes.$Painter$$Systems;
import be.imgn.ecs.tests.changes.$Sentries$$Systems;
import be.imgn.ecs.tests.changes.$Survey$$Systems;
import be.imgn.ecs.tests.changes.$Tallies$$Systems;
import be.imgn.ecs.tests.changes.$Ward$$Systems;
import be.imgn.ecs.tests.changes.$Weathervane$$Systems;
import be.imgn.ecs.tests.changes.components.$Body$$Component;
import be.imgn.ecs.tests.changes.components.$HealthBar$$Component;
import be.imgn.ecs.tests.changes.components.$Hunter$$Component;
import be.imgn.ecs.tests.changes.components.$Meter$$Component;
import be.imgn.ecs.tests.changes.components.$Prey$$Component;
import be.imgn.ecs.tests.components.$Armor$$Component;
import be.imgn.ecs.tests.components.$Brain$$Component;
import be.imgn.ecs.tests.components.$Burning$$Component;
import be.imgn.ecs.tests.components.$Charge$$Component;
import be.imgn.ecs.tests.components.$Chilled$$Component;
import be.imgn.ecs.tests.components.$Corpse$$Component;
import be.imgn.ecs.tests.components.$Crate$$Component;
import be.imgn.ecs.tests.components.$Dead$$Component;
import be.imgn.ecs.tests.components.$Echo$$Component;
import be.imgn.ecs.tests.components.$Ember$$Component;
import be.imgn.ecs.tests.components.$Enemy$$Component;
import be.imgn.ecs.tests.components.$Exploding$$Component;
import be.imgn.ecs.tests.components.$Flare$$Component;
import be.imgn.ecs.tests.components.$Follower$$Component;
import be.imgn.ecs.tests.components.$Frozen$$Component;
import be.imgn.ecs.tests.components.$Health$$Component;
import be.imgn.ecs.tests.components.$Hitbox$$Component;
import be.imgn.ecs.tests.components.$Hostile$$Component;
import be.imgn.ecs.tests.components.$Inventory$$Component;
import be.imgn.ecs.tests.components.$Kindle$$Component;
import be.imgn.ecs.tests.components.$Locus$$Component;
import be.imgn.ecs.tests.components.$Mob$$Component;
import be.imgn.ecs.tests.components.$Muffled$$Component;
import be.imgn.ecs.tests.components.$Poisoned$$Component;
import be.imgn.ecs.tests.components.$Portal$$Component;
import be.imgn.ecs.tests.components.$Position$$Component;
import be.imgn.ecs.tests.components.$Previous$$Component;
import be.imgn.ecs.tests.components.$Shield$$Component;
import be.imgn.ecs.tests.components.$Spark$$Component;
import be.imgn.ecs.tests.components.$Sprite$$Component;
import be.imgn.ecs.tests.components.$Stamina$$Component;
import be.imgn.ecs.tests.components.$Target$$Component;
import be.imgn.ecs.tests.components.$Targeting$$Component;
import be.imgn.ecs.tests.components.$Temperature$$Component;
import be.imgn.ecs.tests.components.$Trigger$$Component;
import be.imgn.ecs.tests.components.$Velocity$$Component;
import be.imgn.ecs.tests.components.$Vitality$$Component;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Target;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.kinds.$Batcher$$Systems;
import be.imgn.ecs.tests.kinds.$Chores$$Systems;
import be.imgn.ecs.tests.kinds.$Metronome$$Systems;
import be.imgn.ecs.tests.kinds.$Rhythm$$Systems;
import be.imgn.ecs.tests.kinds.$Tamperer$$Systems;
import be.imgn.ecs.tests.modules.$Crowd$$Systems;
import be.imgn.ecs.tests.modules.$Stepper$$Systems;
import be.imgn.ecs.tests.modules.$Tracker$$Systems;
import be.imgn.ecs.tests.modules.components.$Badge$$Component;
import be.imgn.ecs.tests.modules.components.$Glow$$Component;
import be.imgn.ecs.tests.observers.$Alpha$$Systems;
import be.imgn.ecs.tests.observers.$Armory$$Systems;
import be.imgn.ecs.tests.observers.$Audio$$Systems;
import be.imgn.ecs.tests.observers.$Bookkeeping$$Systems;
import be.imgn.ecs.tests.observers.$Drifter$$Systems;
import be.imgn.ecs.tests.observers.$Embers$$Systems;
import be.imgn.ecs.tests.observers.$Failing$$Systems;
import be.imgn.ecs.tests.observers.$Freeze$$Systems;
import be.imgn.ecs.tests.observers.$Heat$$Value;
import be.imgn.ecs.tests.observers.$ListenerPosition$$Value;
import be.imgn.ecs.tests.observers.$Scripted$$Systems;
import be.imgn.ecs.tests.observers.$VitalityRules$$Systems;
import be.imgn.ecs.tests.observers.$Wards$$Systems;
import be.imgn.ecs.tests.observers.$Zeta$$Systems;
import be.imgn.ecs.tests.ordering.$Arrow$$Systems;
import be.imgn.ecs.tests.ordering.$Effects$$Systems;
import be.imgn.ecs.tests.ordering.$Followers$$Systems;
import be.imgn.ecs.tests.ordering.$Kindling$$Systems;
import be.imgn.ecs.tests.ordering.$Lifecycle$$Systems;
import be.imgn.ecs.tests.ordering.$Spawning$$Systems;
import be.imgn.ecs.tests.ordering.$Watch$$Systems;
import be.imgn.ecs.tests.parallel.$Adagio$$Systems;
import be.imgn.ecs.tests.parallel.$Beat$$Value;
import be.imgn.ecs.tests.parallel.$Beats$$Systems;
import be.imgn.ecs.tests.parallel.$Bodies$$Systems;
import be.imgn.ecs.tests.parallel.$Busywork$$Systems;
import be.imgn.ecs.tests.parallel.$Coda$$Systems;
import be.imgn.ecs.tests.parallel.$Earlier$$Systems;
import be.imgn.ecs.tests.parallel.$Faulting$$Systems;
import be.imgn.ecs.tests.parallel.$Handoff$$Systems;
import be.imgn.ecs.tests.parallel.$Later$$Systems;
import be.imgn.ecs.tests.parallel.$Left$$Systems;
import be.imgn.ecs.tests.parallel.$Phase$$Value;
import be.imgn.ecs.tests.parallel.$Placement$$Systems;
import be.imgn.ecs.tests.parallel.$Pressure$$Value;
import be.imgn.ecs.tests.parallel.$Primary$$Systems;
import be.imgn.ecs.tests.parallel.$Right$$Systems;
import be.imgn.ecs.tests.parallel.$Secondary$$Systems;
import be.imgn.ecs.tests.parallel.$Sowing$$Systems;
import be.imgn.ecs.tests.parallel.$Switchboard$$Systems;
import be.imgn.ecs.tests.parallel.$Vacancy$$Systems;
import be.imgn.ecs.tests.parallel.$Visits$$Systems;
import be.imgn.ecs.tests.parallel.$Witness$$Systems;
import be.imgn.ecs.tests.parallel.components.$Elder$$Component;
import be.imgn.ecs.tests.parallel.components.$Fuse$$Component;
import be.imgn.ecs.tests.parallel.components.$Ghost$$Component;
import be.imgn.ecs.tests.parallel.components.$Glint$$Component;
import be.imgn.ecs.tests.parallel.components.$Grain$$Component;
import be.imgn.ecs.tests.parallel.components.$Heat$$Component;
import be.imgn.ecs.tests.parallel.components.$Marked$$Component;
import be.imgn.ecs.tests.parallel.components.$Mass$$Component;
import be.imgn.ecs.tests.parallel.components.$Mote$$Component;
import be.imgn.ecs.tests.parallel.components.$Shard$$Component;
import be.imgn.ecs.tests.parallel.components.$Speed$$Component;
import be.imgn.ecs.tests.parallel.components.$Sprout$$Component;
import be.imgn.ecs.tests.parallel.components.$Ttl$$Component;
import be.imgn.ecs.tests.parallel.components.$Voltage$$Component;
import be.imgn.ecs.tests.relations.$Genealogy$$Systems;
import be.imgn.ecs.tests.relations.$Kinsfolk$$Systems;
import be.imgn.ecs.tests.relations.$Rewriter$$Systems;
import be.imgn.ecs.tests.relations.$Squads$$Systems;
import be.imgn.ecs.tests.relations.$Transforms$$Systems;
import be.imgn.ecs.tests.relations.components.$Clasp$$Component;
import be.imgn.ecs.tests.relations.components.$Global$$Component;
import be.imgn.ecs.tests.relations.components.$Holder$$Component;
import be.imgn.ecs.tests.relations.components.$Ident$$Component;
import be.imgn.ecs.tests.relations.components.$LastAttacker$$Component;
import be.imgn.ecs.tests.relations.components.$Leader$$Component;
import be.imgn.ecs.tests.relations.components.$Local$$Component;
import be.imgn.ecs.tests.relations.components.$Owner$$Component;
import be.imgn.ecs.tests.relations.components.$Targets$$Component;
import be.imgn.ecs.tests.relations.components.$Tether$$Component;
import be.imgn.ecs.tests.relations.components.$Within$$Component;
import be.imgn.ecs.tests.snapshots.$Archivists$$Systems;
import be.imgn.ecs.tests.snapshots.$Forecast$$Systems;
import be.imgn.ecs.tests.snapshots.$Textures$$Systems;
import be.imgn.ecs.tests.snapshots.$Weather$$Value;
import be.imgn.ecs.tests.snapshots.components.$Anchor$$Component;
import be.imgn.ecs.tests.snapshots.components.$Blend$$Component;
import be.imgn.ecs.tests.snapshots.components.$Cooldown$$Component;
import be.imgn.ecs.tests.snapshots.components.$Cue$$Component;
import be.imgn.ecs.tests.snapshots.components.$Foe$$Component;
import be.imgn.ecs.tests.snapshots.components.$Gauge$$Component;
import be.imgn.ecs.tests.snapshots.components.$Hue$$Component;
import be.imgn.ecs.tests.snapshots.components.$PhysicsHandle$$Component;
import be.imgn.ecs.tests.snapshots.components.$Pos$$Component;
import be.imgn.ecs.tests.snapshots.components.$Sealed$$Component;
import be.imgn.ecs.tests.snapshots.components.$Shadow$$Component;
import be.imgn.ecs.tests.snapshots.components.$SpriteTexture$$Component;
import be.imgn.ecs.tests.snapshots.components.$Vel$$Component;
import be.imgn.ecs.tests.snapshots.components.$Vigor$$Component;
import be.imgn.ecs.tests.templates.$Foundry$$Systems;
import be.imgn.ecs.tests.templates.$Lookout$$Systems;
import be.imgn.ecs.tests.templates.$Muster$$Systems;
import be.imgn.ecs.tests.templates.$Sightings$$Systems;
import be.imgn.ecs.tests.templates.$Waves$$Systems;
import be.imgn.ecs.tests.templates.$Yard$$Systems;
import be.imgn.ecs.tests.templates.components.$Bow$$Component;
import be.imgn.ecs.tests.templates.components.$Hull$$Component;
import be.imgn.ecs.tests.templates.components.$Leash$$Component;
import be.imgn.ecs.tests.templates.components.$Pin$$Component;
import be.imgn.ecs.tests.templates.components.$Shell$$Component;
import be.imgn.ecs.tests.templates.components.$Station$$Component;
import be.imgn.ecs.tests.templates.components.$Turret$$Component;
import be.imgn.ecs.tests.values.$ActiveCamera$$Value;
import be.imgn.ecs.tests.values.$Big$$Value;
import be.imgn.ecs.tests.values.$Cameras$$Systems;
import be.imgn.ecs.tests.values.$Count$$Value;
import be.imgn.ecs.tests.values.$Culling$$Systems;
import be.imgn.ecs.tests.values.$Dials$$Systems;
import be.imgn.ecs.tests.values.$Flag$$Value;
import be.imgn.ecs.tests.values.$Forecast$$Value;
import be.imgn.ecs.tests.values.$Gauges$$Systems;
import be.imgn.ecs.tests.values.$Interpolation$$Systems;
import be.imgn.ecs.tests.values.$Letter$$Value;
import be.imgn.ecs.tests.values.$Pace$$Value;
import be.imgn.ecs.tests.values.$Pacer$$Systems;
import be.imgn.ecs.tests.values.$Probes$$Systems;
import be.imgn.ecs.tests.values.$Ratio$$Value;
import be.imgn.ecs.tests.values.$RenderAlpha$$Value;
import be.imgn.ecs.tests.values.$Small$$Value;
import be.imgn.ecs.tests.values.$Sprites$$Systems;
import be.imgn.ecs.tests.values.$Tiny$$Value;
import be.imgn.inject.Key;
import be.imgn.inject.TypeLiteral;
import be.imgn.inject.context.Factory;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// The inject behaviours the engine relies on (vision §9), with the classes both processors generated.
class InjectTest {

    private static final List<Class<?>> DESCRIPTORS = List.of(
            $ChildOf$$Component.class,
            $Brain$$Component.class,
            $Burning$$Component.class,
            $Charge$$Component.class,
            $Crate$$Component.class,
            $Dead$$Component.class,
            $Enemy$$Component.class,
            $Flare$$Component.class,
            $Follower$$Component.class,
            $Frozen$$Component.class,
            $Health$$Component.class,
            $Hitbox$$Component.class,
            $Inventory$$Component.class,
            $Mob$$Component.class,
            $Poisoned$$Component.class,
            $Portal$$Component.class,
            $Previous$$Component.class,
            $Position$$Component.class,
            $Shield$$Component.class,
            $Sprite$$Component.class,
            $Stamina$$Component.class,
            $Target$$Component.class,
            $Targeting$$Component.class,
            $Temperature$$Component.class,
            $Velocity$$Component.class,
            $Body$$Component.class,
            $HealthBar$$Component.class,
            $Hunter$$Component.class,
            $Meter$$Component.class,
            $Prey$$Component.class,
            $Armor$$Component.class,
            $Chilled$$Component.class,
            $Corpse$$Component.class,
            $Echo$$Component.class,
            $Ember$$Component.class,
            $Exploding$$Component.class,
            $Hostile$$Component.class,
            $Kindle$$Component.class,
            $Locus$$Component.class,
            $Muffled$$Component.class,
            $Spark$$Component.class,
            $Trigger$$Component.class,
            $Vitality$$Component.class,
            $Clasp$$Component.class,
            $Global$$Component.class,
            $Holder$$Component.class,
            $Ident$$Component.class,
            $LastAttacker$$Component.class,
            $Leader$$Component.class,
            $Local$$Component.class,
            $Owner$$Component.class,
            $Targets$$Component.class,
            $Tether$$Component.class,
            $Within$$Component.class,
            $Bow$$Component.class,
            $Hull$$Component.class,
            $Leash$$Component.class,
            $Pin$$Component.class,
            $Shell$$Component.class,
            $Station$$Component.class,
            $Turret$$Component.class,
            $Elder$$Component.class,
            $Fuse$$Component.class,
            $Ghost$$Component.class,
            $Glint$$Component.class,
            $Grain$$Component.class,
            $Heat$$Component.class,
            $Marked$$Component.class,
            $Mass$$Component.class,
            $Mote$$Component.class,
            $Shard$$Component.class,
            $Speed$$Component.class,
            $Sprout$$Component.class,
            $Ttl$$Component.class,
            $Voltage$$Component.class,
            $Anchor$$Component.class,
            $Blend$$Component.class,
            $Cooldown$$Component.class,
            $Cue$$Component.class,
            $Foe$$Component.class,
            $Gauge$$Component.class,
            $Hue$$Component.class,
            be.imgn.ecs.tests.snapshots.components.$Marked$$Component.class,
            $PhysicsHandle$$Component.class,
            $Pos$$Component.class,
            $Sealed$$Component.class,
            $Shadow$$Component.class,
            $SpriteTexture$$Component.class,
            $Vel$$Component.class,
            $Vigor$$Component.class,
            $Badge$$Component.class,
            $Glow$$Component.class);

    private static final List<Class<?>> CONTRIBUTIONS = List.of(
            $Caretaker$$Systems.class,
            $Chase$$Systems.class,
            $Combat$$Systems.class,
            $Decay$$Systems.class,
            $Drift$$Systems.class,
            $Gate$$Systems.class,
            $Hazards$$Systems.class,
            $Inspection$$Systems.class,
            $Meddler$$Systems.class,
            $Movement$$Systems.class,
            $OrderA$$Systems.class,
            $OrderA$Nested$$Systems.class,
            $OrderB$$Systems.class,
            $Pairs$$Systems.class,
            $Ponderer$$Systems.class,
            $Recharger$$Systems.class,
            $Referee$$Systems.class,
            $Reinforcements$$Systems.class,
            $Respawn$$Systems.class,
            $Saboteur$$Systems.class,
            $Scout$$Systems.class,
            $Spawner$$Systems.class,
            $Sweeper$$Systems.class,
            $TargetCleanup$$Systems.class,
            $Tender$$Systems.class,
            $Warden$$Systems.class,
            $Welcome$$Systems.class,
            $Beacon$$Systems.class,
            $Lamp$$Systems.class,
            $Operator$$Systems.class,
            $Pulse$$Systems.class,
            $ShuffleA$$Systems.class,
            $ShuffleB$$Systems.class,
            $ShuffleC$$Systems.class,
            $Batcher$$Systems.class,
            $Chores$$Systems.class,
            $Metronome$$Systems.class,
            $Rhythm$$Systems.class,
            $Tamperer$$Systems.class,
            $Arrow$$Systems.class,
            be.imgn.ecs.tests.ordering.$Combat$$Systems.class,
            $Effects$$Systems.class,
            $Followers$$Systems.class,
            $Kindling$$Systems.class,
            $Lifecycle$$Systems.class,
            be.imgn.ecs.tests.ordering.$Movement$$Systems.class,
            $Spawning$$Systems.class,
            $Watch$$Systems.class,
            $Cameras$$Systems.class,
            $Culling$$Systems.class,
            $Dials$$Systems.class,
            $Gauges$$Systems.class,
            $Interpolation$$Systems.class,
            $Pacer$$Systems.class,
            $Probes$$Systems.class,
            $Sprites$$Systems.class,
            $Arrivals$$Systems.class,
            $Broadphase$$Systems.class,
            $Clerk$$Systems.class,
            $Combos$$Systems.class,
            $Fragility$$Systems.class,
            $HealthBars$$Systems.class,
            $Hunting$$Systems.class,
            $Injuries$$Systems.class,
            $Lookers$$Systems.class,
            $Mirror$$Systems.class,
            $Painter$$Systems.class,
            $Sentries$$Systems.class,
            $Survey$$Systems.class,
            $Tallies$$Systems.class,
            $Ward$$Systems.class,
            $Weathervane$$Systems.class,
            $Alpha$$Systems.class,
            $Armory$$Systems.class,
            $Audio$$Systems.class,
            $Bookkeeping$$Systems.class,
            $Drifter$$Systems.class,
            $Embers$$Systems.class,
            $Failing$$Systems.class,
            $Freeze$$Systems.class,
            $Scripted$$Systems.class,
            $VitalityRules$$Systems.class,
            $Wards$$Systems.class,
            $Zeta$$Systems.class,
            $Genealogy$$Systems.class,
            $Kinsfolk$$Systems.class,
            $Rewriter$$Systems.class,
            $Squads$$Systems.class,
            $Transforms$$Systems.class,
            be.imgn.ecs.tests.templates.$Armory$$Systems.class,
            $Foundry$$Systems.class,
            $Muster$$Systems.class,
            $Sightings$$Systems.class,
            $Lookout$$Systems.class,
            $Waves$$Systems.class,
            $Yard$$Systems.class,
            $Adagio$$Systems.class,
            $Beats$$Systems.class,
            $Bodies$$Systems.class,
            $Busywork$$Systems.class,
            $Coda$$Systems.class,
            $Earlier$$Systems.class,
            $Faulting$$Systems.class,
            $Handoff$$Systems.class,
            $Later$$Systems.class,
            $Left$$Systems.class,
            $Placement$$Systems.class,
            $Primary$$Systems.class,
            $Right$$Systems.class,
            $Secondary$$Systems.class,
            $Sowing$$Systems.class,
            $Switchboard$$Systems.class,
            $Vacancy$$Systems.class,
            $Visits$$Systems.class,
            $Witness$$Systems.class,
            $Archivists$$Systems.class,
            $Forecast$$Systems.class,
            $Textures$$Systems.class,
            $Crowd$$Systems.class,
            be.imgn.ecs.tests.modules.$Painter$$Systems.class,
            $Stepper$$Systems.class,
            $Tracker$$Systems.class);

    private static final List<Class<?>> VALUES = List.of(
            $ActiveCamera$$Value.class,
            $Big$$Value.class,
            $Count$$Value.class,
            $Flag$$Value.class,
            $Forecast$$Value.class,
            $Letter$$Value.class,
            $Pace$$Value.class,
            $Ratio$$Value.class,
            $RenderAlpha$$Value.class,
            $Small$$Value.class,
            $Tiny$$Value.class,
            $Gust$$Value.class,
            $Heat$$Value.class,
            $ListenerPosition$$Value.class,
            $Beat$$Value.class,
            $Phase$$Value.class,
            $Pressure$$Value.class,
            $Weather$$Value.class);

    @Test
    void factoriesExistForTheHosts() {
        try (var injector = Injectors.create()) {
            // TargetCleanup has no @Inject constructor: only the contribution's Provider<TargetCleanup> asks for it.
            for (var host : List.of(TargetCleanup.class, Movement.class, OrderA.Nested.class, Spawner.class)) {
                assertThat(injector.getBeanDefinition(Key.of(host)))
                        .as(host.getName())
                        .get()
                        .isInstanceOf(Factory.class);
            }
        }
    }

    // inject creates beans through generated factories only, so these instances prove the factories of the generated
    // component descriptors, contributions and value descriptors exist.
    @Test
    void contributionsReplaceTheDefaultEmptySets() {
        try (var injector = Injectors.create()) {
            var descriptors = injector.getInstance(new TypeLiteral<Set<ComponentDescriptor>>() {});
            var contributions = injector.getInstance(new TypeLiteral<Set<SystemContribution>>() {});
            var values = injector.getInstance(new TypeLiteral<Set<ValueDescriptor>>() {});

            assertThat(descriptors).<Type>extracting(Object::getClass).containsExactlyInAnyOrderElementsOf(DESCRIPTORS);
            assertThat(contributions)
                    .<Type>extracting(Object::getClass)
                    .containsExactlyInAnyOrderElementsOf(CONTRIBUTIONS);
            assertThat(values).<Type>extracting(Object::getClass).containsExactlyInAnyOrderElementsOf(VALUES);
        }
    }

    @Test
    void singletonHostSharedWithApplicationCode() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var spawner = injector.getInstance(Spawner.class);
            var at = engine.world().newValue(Position.class);

            spawner.spawn(at);
            spawner.spawn(at);
            engine.systems(Scoring.class).tick(1);

            assertThat(spawner.seen()).isEqualTo(2);
            assertThat(injector.getInstance(Spawner.class)).isSameAs(spawner);
        }
    }

    @Test
    void worldInjectedIntoAHost() {
        try (var injector = Injectors.create()) {
            var spawner = injector.getInstance(Spawner.class);
            var engine = injector.getInstance(Engine.class);

            assertThat(spawner.world()).isSameAs(engine.world()).isSameAs(injector.getInstance(World.class));
        }
    }

    @Test
    void providerOfEngineInAHost() {
        try (var injector = Injectors.create()) {
            var engine = injector.getInstance(Engine.class);
            var referee = injector.getInstance(Referee.class);
            var world = engine.world();
            world.add(world.create(), world.newValue(Target.class));
            world.create();

            engine.systems(Scoring.class).tick(1);

            assertThat(referee.engine()).isSameAs(engine);
            assertThat(referee.counted()).isEqualTo(2);
        }
    }

    @Test
    void anInjectorOverrideReachesTheSystem() {
        try (var injector = Injectors.builder()
                .bind(PhysicsSettings.class, new PhysicsSettings(2))
                .build()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var entity = world.create();
            var position = world.newValue(Position.class);
            position.x(1);
            var velocity = world.newValue(Velocity.class);
            velocity.dx(3);
            velocity.dy(-1);
            world.add(entity, position);
            world.add(entity, velocity);

            engine.systems(Simulation.class).tick(0.5f);
            engine.systems(Inspect.class).tick(0);

            assertThat(injector.getInstance(Readings.class).get(entity, PositionReading.class))
                    .isEqualTo(new PositionReading(4, -1));
        }
    }
}

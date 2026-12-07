package be.imgn.ecs.tests;

import static be.imgn.ecs.testing.EcsAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.ecs.testing.TestEngine;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.modules.Beacon;
import be.imgn.ecs.tests.modules.Counts;
import be.imgn.ecs.tests.modules.Drawing;
import be.imgn.ecs.tests.modules.Painter;
import be.imgn.ecs.tests.modules.Stepper;
import be.imgn.ecs.tests.modules.Stepping;
import be.imgn.ecs.tests.modules.Tracker;
import be.imgn.ecs.tests.modules.components.Badge;
import be.imgn.ecs.tests.modules.components.Glow;
import java.lang.annotation.Annotation;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// `ecs-testing`: every builder option, every assertion and the message each fails with.
class TestEngineTest {

    private static final float HALF = 0.5f;

    private static TestEngine.Builder builder() {
        return TestEngine.builder().config(Injectors.config());
    }

    private static String handle(long entity) {
        return "0x%016x".formatted(entity);
    }

    @Test
    void moveAppliesVelocity() {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            long entity = world.create();
            world.add(entity, world.newValue(Position.class));
            var velocity = world.newValue(Velocity.class);
            velocity.dx(2);
            world.add(entity, velocity);

            test.tick(Stepping.class, HALF);

            assertThat(test)
                    .entity(entity)
                    .isAlive()
                    .has(Position.class, Velocity.class)
                    .component(Position.class)
                    .extracting(Position::x)
                    .isEqualTo(1f);
            assertThat(test).hasEntitiesMatching(Aspect.with(Position.class).without(Frozen.class), 1);
        }
    }

    @Test
    void aHostNoneOfWhoseMembersIsBuiltIsNeverConstructed() {
        // A host named twice is kept once.
        try (var test = builder().hosts(Stepper.class, Stepper.class).build()) {
            var world = test.world();
            world.add(world.create(), Badge.class);
            test.tick(Stepping.class, HALF);
            var counts = test.injector().getInstance(Counts.class);

            // Stepper's system and observer share one instance; Tracker and Painter are bound but never created.
            assertThat(counts.stepper()).isOne();
            assertThat(counts.badged()).isOne();
            assertThat(counts.tracker()).isZero();
            assertThat(counts.painter()).isZero();
            assertThat(test.engine().hasSystem(Stepper.class, "step")).isTrue();
            assertThat(test.engine().hasSystem(Tracker.class, "track")).isFalse();
        }
    }

    @Test
    void hostsAndGroupsAreAndedWithTheConfigurationsFilters() {
        try (var test = TestEngine.builder()
                .config(Injectors.config().hostFilter(host -> host != Tracker.class))
                .hosts(Stepper.class, Tracker.class, Painter.class)
                .groups(Set.<Class<? extends Annotation>>of(Stepping.class))
                .build()) {
            var engine = test.engine();

            assertThat(engine.hasSystem(Stepper.class, "step")).isTrue();
            assertThat(engine.hasSystem(Tracker.class, "track")).isFalse();
            assertThat(engine.hasSystem(Painter.class, "paint")).isFalse();
            assertThat(engine.hasSystem(Painter.class, "prime")).isFalse();
            // A standalone system is kept by its host only.
            assertThat(engine.hasSystem(Painter.class, "overlay")).isTrue();
            assertThat(test.injector().getInstance(Counts.class).tracker()).isZero();
        }
        try (var test = TestEngine.builder()
                .config(Injectors.config().groupFilter(group -> group != Stepping.class))
                .hosts(Stepper.class, Painter.class)
                .groups(Set.<Class<? extends Annotation>>of(Stepping.class, Drawing.class))
                .build()) {
            assertThat(test.engine().hasSystem(Stepper.class, "step")).isFalse();
            assertThat(test.engine().hasSystem(Painter.class, "paint")).isTrue();
        }
    }

    @Test
    void bindingTheEngineConfigurationIsRejected() {
        var builder = TestEngine.builder();

        assertThatThrownBy(() -> builder.bind(EngineConfig.class, EngineConfig.defaults()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("EngineConfig is bound by the test engine: use config(EngineConfig), which hosts and"
                        + " groups filter");
    }

    @Test
    void aPropertyOfTheTestEngineDrivesAConditionalHost() {
        try (var on = builder()
                        .property("ecs.tests.beacon", "on")
                        .hosts(Beacon.class)
                        .build();
                var off = builder().hosts(Beacon.class).build()) {
            on.tick(Stepping.class, HALF);

            assertThat(on.engine().hasSystem(Beacon.class, "flash")).isTrue();
            assertThat(on.injector().getInstance(Counts.class).flashed()).isOne();
            assertThat(off.engine().hasSystem(Beacon.class, "flash")).isFalse();
        }
        // A later value replaces an earlier one.
        try (var test = builder()
                .property("ecs.tests.beacon", "on")
                .property("ecs.tests.beacon", "off")
                .hosts(Beacon.class)
                .build()) {
            assertThat(test.engine().hasSystem(Beacon.class, "flash")).isFalse();
        }
    }

    @Test
    void propertiesSetSeveralAtOnce() {
        try (var test = builder()
                .properties(Map.of("ecs.tests.beacon", "on", "unused", "x"))
                .hosts(Beacon.class)
                .build()) {
            assertThat(test.engine().hasSystem(Beacon.class, "flash")).isTrue();
        }
    }

    @Test
    @SuppressWarnings("NullAway")
    void propertiesRejectNulls() {
        var builder = TestEngine.builder();
        var withNullName = new HashMap<String, String>();
        withNullName.put(null, "on");
        var withNullValue = new HashMap<String, String>();
        withNullValue.put("ecs.tests.beacon", null);

        assertThatThrownBy(() -> builder.property(null, "on"))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("name");
        assertThatThrownBy(() -> builder.property("ecs.tests.beacon", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("value");
        assertThatThrownBy(() -> builder.properties(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("properties");
        assertThatThrownBy(() -> builder.properties(withNullName))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("property name");
        assertThatThrownBy(() -> builder.properties(withNullValue))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("property value");
    }

    @Test
    void aBoundBeanReplacesItsBinding() {
        var counts = new Counts();
        try (var test =
                builder().bind(Counts.class, counts).hosts(Stepper.class).build()) {
            assertThat(test.injector().getInstance(Counts.class)).isSameAs(counts);
            assertThat(counts.stepper()).isOne();
        }
    }

    @Test
    void theEngineTheWorldAndTheInjectorAreTheTestEnginesOwn() {
        try (var test = builder().hosts(Stepper.class).build()) {
            assertThat(test.injector().getInstance(Engine.class)).isSameAs(test.engine());
            assertThat(test.injector().getInstance(World.class))
                    .isSameAs(test.world())
                    .isSameAs(test.engine().world());
        }
    }

    @Test
    void closingStopsTheWorkersAndASecondCloseDoesNothing() throws InterruptedException {
        var factory = new RecordingFactory();
        var test = TestEngine.builder()
                .config(EngineConfig.defaults().workers(factory, 2))
                .hosts(Stepper.class)
                .build();
        test.tick(Stepping.class, HALF);

        test.close();
        test.close();

        assertThat(factory.threads()).hasSize(2);
        for (var thread : factory.threads()) {
            thread.join(10_000);
            assertThat(thread.isAlive()).as(thread.getName()).isFalse();
        }
        assertThatThrownBy(() -> test.tick(Stepping.class, HALF)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void worldAndEntityAssertionsPassOnAMatchingWorld() {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            assertThat(test).hasNoEntities().hasEntityCount(0);
            var placed = world.create();
            world.add(placed, world.newValue(Position.class));
            world.add(placed, Badge.class);
            var gone = world.create();
            world.destroy(gone);

            assertThat(test).hasEntityCount(1).hasEntitiesMatching(Aspect.with(Position.class), 1);
            assertThat(test)
                    .entity(placed)
                    .isAlive()
                    .has(Position.class, Badge.class)
                    .doesNotHave(Velocity.class);
            assertThat(test).entity(gone).isDestroyed();
        }
    }

    @Test
    void worldAssertionsFailWithTheActualState() {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            world.add(world.create(), world.newValue(Position.class));
            world.create();
            var aspect = Aspect.with(Position.class);

            assertThatThrownBy(() -> assertThat(test).hasEntityCount(3))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected the world to hold 3 entities but it holds 2");
            assertThatThrownBy(() -> assertThat(test).hasNoEntities())
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected the world to hold no entities but it holds 2");
            assertThatThrownBy(() -> assertThat(test).hasEntitiesMatching(aspect, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected 2 entities matching " + aspect + " but 1 match");
        }
    }

    @Test
    void entityAssertionsFailNamingTheHandleAndTheActualState() {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            var placed = world.create();
            world.add(placed, world.newValue(Position.class));
            var gone = world.create();
            world.destroy(gone);
            var position = Position.class.getName();
            var velocity = Velocity.class.getName();

            assertThatThrownBy(() -> assertThat(test).entity(gone).isAlive())
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(gone) + " to be alive but it is destroyed");
            assertThatThrownBy(() -> assertThat(test).entity(placed).isDestroyed())
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(placed) + " to be destroyed but it is alive");
            assertThatThrownBy(() -> assertThat(test).entity(placed).has(Position.class, Velocity.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(placed) + " to have [" + position + ", " + velocity
                            + "] but it lacks [" + velocity + "]");
            assertThatThrownBy(() -> assertThat(test).entity(gone).has(Position.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(gone) + " to have [" + position + "] but it is destroyed");
            assertThatThrownBy(() -> assertThat(test).entity(placed).doesNotHave(Velocity.class, Position.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(placed) + " not to have [" + velocity + ", " + position
                            + "] but it has [" + position + "]");
            assertThatThrownBy(() -> assertThat(test).entity(gone).component(Position.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(gone) + " to have component " + position
                            + " but it is destroyed");
            assertThatThrownBy(() -> assertThat(test).entity(placed).component(Velocity.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity " + handle(placed) + " to have component " + velocity
                            + " but it lacks it");
            assertThatThrownBy(() -> assertThat(test).entity(placed).component(Badge.class))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(Badge.class.getName() + " is a tag, which stores nothing: use has");
        }
    }

    @Test
    void componentReadsADetachedValueInEitherShape() {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            var entity = world.create();
            var position = world.newValue(Position.class);
            position.x(3);
            world.add(entity, position);
            var glow = new Glow();
            glow.level = 0.25f;
            world.add(entity, glow);

            assertThat(test)
                    .entity(entity)
                    .component(Position.class)
                    .extracting(Position::x)
                    .isEqualTo(3f);
            assertThat(test)
                    .entity(entity)
                    .component(Glow.class)
                    .extracting(read -> read.level)
                    .isEqualTo(0.25f);
            assertThat(test).entity(entity).component(Glow.class).isNotSameAs(glow);
        }
    }

    @Test
    void equalAspectsShareOneCachedQuery() throws ReflectiveOperationException {
        try (var test = builder().hosts(Stepper.class).build()) {
            var world = test.world();
            world.add(world.create(), world.newValue(Position.class));

            // Three equal aspects, each built anew, and one other.
            for (var i = 0; i < 3; i++) {
                assertThat(test).hasEntitiesMatching(Aspect.with(Position.class).without(Frozen.class), 1);
            }
            // A change filter counts from the query's build on: the earlier add is not seen.
            assertThat(test).hasEntitiesMatching(Aspect.with(Position.class).changed(Position.class), 0);

            var field = TestEngine.class.getDeclaredField("queries");
            field.setAccessible(true);
            assertThat((Map<?, ?>) field.get(test)).hasSize(2);
        }
    }
}

package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.PreRender;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Follower;
import be.imgn.ecs.tests.components.Hitbox;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Targeting;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.ordering.Recorder;
import be.imgn.ecs.tests.ordering.Watch;
import be.imgn.gaia.processing.testing.TestCompiler;
import be.imgn.inject.Injector;
import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// The defined order of the shipped groups and their phases, over the vision's example, with its flush point.
class OrderingTest {

    private static final JavaFileObject ARENA = TestCompiler.source("fixture.Arena", """
            package fixture;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation
            @Target(ElementType.METHOD)
            public @interface Arena {}
            """);

    private static final JavaFileObject MOVEMENT = TestCompiler.source("fixture.Movement", """
            package fixture;

            import be.imgn.ecs.tests.ordering.Recorder;
            import be.imgn.inject.Inject;

            public final class Movement {
                private final Recorder recorder;

                @Inject
                public Movement(Recorder recorder) {
                    this.recorder = recorder;
                }

                @Arena
                void move() {
                    recorder.add("Movement.move");
                }

                @Arena
                void countFrames() {
                    recorder.add("Movement.countFrames");
                }
            }
            """);

    private static final JavaFileObject EFFECTS = TestCompiler.source("fixture.Effects", """
            package fixture;

            import be.imgn.ecs.tests.ordering.Recorder;
            import be.imgn.inject.Inject;

            public final class Effects {
                private final Recorder recorder;

                @Inject
                public Effects(Recorder recorder) {
                    this.recorder = recorder;
                }

                @Arena
                void explode() {
                    recorder.add("Effects.explode");
                }
            }
            """);

    private static final JavaFileObject COMBAT = TestCompiler.source("fixture.Combat", """
            package fixture;

            import be.imgn.ecs.After;
            import be.imgn.ecs.Before;
            import be.imgn.ecs.tests.ordering.Recorder;
            import be.imgn.inject.Inject;

            public final class Combat {
                private final Recorder recorder;

                @Inject
                public Combat(Recorder recorder) {
                    this.recorder = recorder;
                }

                @Arena
                @After(Movement.class)
                @Before(value = Effects.class, method = "explode")
                void collide() {
                    recorder.add("Combat.collide");
                }

                @Arena
                @Before(method = "collide")
                void aim() {
                    recorder.add("Combat.aim");
                }
            }
            """);

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Recorder recorder = injector.getInstance(Recorder.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void anUpdateTickRunsEveryPhaseInTheDefinedOrder() {
        spawnOneOfEach();

        engine.systems(Update.class).tick(0.5f);

        assertThat(recorder.entries())
                .containsExactly(
                        "Lifecycle.begin",
                        "Combat.aim",
                        "Movement.move",
                        "Movement.friction",
                        "Movement.countFrames",
                        "Movement.autosave(0.5)",
                        "Combat.collide",
                        "Effects.explode",
                        "Spawning.spawn",
                        "Lifecycle.end",
                        "Followers.follow");
    }

    @Test
    void theOrderIsTheSameOnEveryTick() {
        spawnOneOfEach();
        var update = engine.systems(Update.class);
        update.tick(0.5f);
        var first = recorder.entries();
        recorder.clear();

        update.tick(0.5f);

        assertThat(recorder.entries()).isEqualTo(first);
    }

    @Test
    void aRenderTickRunsEveryPhaseAndAnEmptyPhaseStillOrdersItsNeighbours() {
        engine.systems(Render.class).tick(1f / 60);

        // Arrow sorts before Lifecycle, but its phase follows the empty overlay phase, which follows post-render.
        assertThat(recorder.entries())
                .containsExactly("Lifecycle.prepare", "Lifecycle.draw", "Lifecycle.present", "Arrow.point");
    }

    @Test
    void aPhaseIsTickedWithItsGroupOnly() {
        assertThatThrownBy(() -> engine.systems(PreUpdate.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(PreUpdate.class.getName())
                .hasMessageContaining(Update.class.getName());
        assertThatThrownBy(() -> engine.systems(PreRender.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theFlushPointAppliesTheCommandsOfEarlierPhasesAndSystemsBeforeLaterOnes() {
        var watch = injector.getInstance(Watch.class);
        var update = engine.systems(Update.class);

        // Lifecycle.begin (pre-update) and Kindling.kindle (update) each create a flare through their buffers.
        update.tick(0.5f);

        assertThat(watch.early()).isZero();
        assertThat(watch.late()).isEqualTo(2);

        update.tick(0.5f);

        assertThat(watch.early()).isEqualTo(2);
        assertThat(watch.late()).isEqualTo(2 + 4);
    }

    // Movement, Effects and Combat compiled into separate directories, Combat against the other two, and loaded in
    // both orders: the contributions come in the class path's order, the defined order does not.
    @Test
    void theOrderDoesNotDependOnTheClassPathOrder(@TempDir Path directory) {
        var arena = compile(directory.resolve("arena"), List.of(), ARENA);
        var movement = compile(directory.resolve("movement"), List.of(arena), MOVEMENT);
        var effects = compile(directory.resolve("effects"), List.of(arena), EFFECTS);
        var combat = compile(directory.resolve("combat"), List.of(arena, movement, effects), COMBAT);
        var expected =
                List.of("Combat.aim", "Movement.move", "Movement.countFrames", "Combat.collide", "Effects.explode");

        assertThat(order(List.of(arena, movement, effects, combat))).isEqualTo(expected);
        assertThat(order(List.of(combat, effects, movement, arena))).isEqualTo(expected);
    }

    private static Path compile(Path directory, List<Path> classPath, JavaFileObject source) {
        var compilation = IsolatedFixture.compile(classPath, source);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, directory);
    }

    private static List<String> order(List<Path> classes) {
        var entries = new ArrayList<String>();
        IsolatedFixture.run(classes, fixture -> {
            var arena = IsolatedFixture.load("fixture.Arena").asSubclass(Annotation.class);
            fixture.getInstance(Engine.class).systems(arena).tick(1);
            entries.addAll(fixture.getInstance(Recorder.class).entries());
        });
        return entries;
    }

    private void spawnOneOfEach() {
        var entity = world.create();
        world.add(entity, world.newValue(Position.class));
        var velocity = world.newValue(Velocity.class);
        velocity.dx(1);
        world.add(entity, velocity);
        world.add(entity, world.newValue(Hitbox.class));
        world.add(entity, world.newValue(Targeting.class));
        world.add(entity, world.newValue(Follower.class));
    }
}

package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SnapshotFormatException;
import be.imgn.ecs.World;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Snapshots across separately compiled versions of the same components, each loaded alone by the isolated mode of
/// [IsolatedFixture]: the shared `Health` evolved (a field added with an initializer, one removed, one widened) and
/// narrowed, an enum with a constant removed, reordered and inserted, components the reader no longer has, and a
/// plain reference holder read back as a relationship whose saved target is dead.
class SnapshotEvolutionTest {

    // The version that writes: Health v1, an enum column, a component the readers lack, and a reference holder whose
    // target is destroyed before the save.
    private static final JavaFileObject HEALTH_V1 = TestCompiler.source("be.imgn.ecs.tests.components.Health", """
            package be.imgn.ecs.tests.components;

            import be.imgn.ecs.Component;

            @Component
            public class Health {
                public int points;
                public int armor;
            }
            """);
    private static final JavaFileObject RANK_V1 = TestCompiler.source("fixture.Rank", """
            package fixture;

            public enum Rank { LOW, MID, HIGH }
            """);
    private static final JavaFileObject BADGE = TestCompiler.source("fixture.Badge", """
            package fixture;

            import be.imgn.ecs.Component;

            @Component
            public class Badge {
                public Rank rank = Rank.MID;
            }
            """);
    private static final JavaFileObject EXTRA = TestCompiler.source("fixture.Extra", """
            package fixture;

            import be.imgn.ecs.Component;

            @Component
            public class Extra {
                public int n;
            }
            """);
    private static final JavaFileObject PLAIN_TIE = TestCompiler.source("fixture.Tie", """
            package fixture;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;

            @Component
            public class Tie {
                @EntityRef
                public long target;
                public int knot;
            }
            """);
    private static final JavaFileObject WRITER = TestCompiler.source("fixture.Writer", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.ecs.tests.components.Health;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Writer implements BiFunction<Injector, String, String> {

                public Writer() {}

                @Override
                public String apply(Injector injector, String step) {
                    var world = injector.getInstance(Engine.class).world();
                    if (step.equals("high")) {
                        var badge = new Badge();
                        badge.rank = Rank.HIGH;
                        var entity = world.create();
                        world.add(entity, badge);
                        return Long.toString(entity);
                    }
                    var health = new Health();
                    health.points = 7;
                    health.armor = 2;
                    var wounded = world.create();
                    world.add(wounded, health);
                    health.points = 9;
                    health.armor = 4;
                    var extra = new Extra();
                    extra.n = 5;
                    var extended = world.create();
                    world.add(extended, health);
                    world.add(extended, extra);
                    var badge = new Badge();
                    badge.rank = Rank.MID;
                    var mid = world.create();
                    world.add(mid, badge);
                    badge.rank = Rank.LOW;
                    var low = world.create();
                    world.add(low, badge);
                    var gone = world.create();
                    var tie = new Tie();
                    tie.target = gone;
                    tie.knot = 3;
                    var tied = world.create();
                    world.add(tied, tie);
                    world.destroy(gone);
                    return wounded + " " + extended + " " + mid + " " + low + " " + tied;
                }
            }
            """);

    // The version that reads the evolution: Health v2, the enum with HIGH removed and the rest reordered around an
    // inserted constant, recording observers; no Extra and no Tie.
    private static final JavaFileObject HEALTH_V2 = TestCompiler.source("be.imgn.ecs.tests.components.Health", """
            package be.imgn.ecs.tests.components;

            import be.imgn.ecs.Component;

            @Component
            public class Health {
                public long points;
                public int shield = 10;
            }
            """);
    private static final JavaFileObject RANK_V2 = TestCompiler.source("fixture.Rank", """
            package fixture;

            public enum Rank { TOP, MID, LOW }
            """);
    private static final JavaFileObject LOG = TestCompiler.source("fixture.Log", """
            package fixture;

            import be.imgn.inject.Inject;
            import be.imgn.inject.Singleton;
            import java.util.ArrayList;
            import java.util.List;

            @Singleton
            public final class Log {
                private final List<String> entries = new ArrayList<>();

                @Inject
                public Log() {}

                public void add(String entry) {
                    entries.add(entry);
                }

                public List<String> entries() {
                    return List.copyOf(entries);
                }
            }
            """);
    private static final JavaFileObject HEALTH_WATCH = TestCompiler.source("fixture.Watch", """
            package fixture;

            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.tests.components.Health;
            import be.imgn.inject.Inject;

            public final class Watch {
                private final Log log;

                @Inject
                public Watch(Log log) {
                    this.log = log;
                }

                @OnAdd
                void health(@Read Health health, @EntityId long entity) {
                    log.add("add Health " + entity + " " + health.points + " " + health.shield);
                }

                @OnAdd
                void badge(@Read Badge badge, @EntityId long entity) {
                    log.add("add Badge " + entity + " " + badge.rank);
                }
            }
            """);
    private static final JavaFileObject READER = TestCompiler.source("fixture.Reader", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.ecs.tests.components.Health;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Reader implements BiFunction<Injector, String, String> {

                public Reader() {}

                @Override
                public String apply(Injector injector, String step) {
                    var world = injector.getInstance(Engine.class).world();
                    if (step.equals("log")) {
                        return String.join("; ", injector.getInstance(Log.class).entries());
                    }
                    if (step.equals("seed")) {
                        var health = new Health();
                        health.points = 1;
                        var entity = world.create();
                        world.add(entity, health);
                        return Long.toString(entity);
                    }
                    var entity = Long.parseLong(step.substring(step.indexOf(' ') + 1));
                    if (step.startsWith("health ")) {
                        var health = world.newValue(Health.class);
                        world.store(Health.class).read(entity, health);
                        return health.points + " " + health.shield;
                    }
                    var badge = world.newValue(Badge.class);
                    world.store(Badge.class).read(entity, badge);
                    return String.valueOf(badge.rank);
                }
            }
            """);

    // An incompatible version: Health's points narrowed.
    private static final JavaFileObject HEALTH_V3 = TestCompiler.source("be.imgn.ecs.tests.components.Health", """
            package be.imgn.ecs.tests.components;

            import be.imgn.ecs.Component;

            @Component
            public class Health {
                public short points;
            }
            """);

    private static final JavaFileObject READER_V3 = TestCompiler.source("fixture.Reader", """
            package fixture;

            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Reader implements BiFunction<Injector, String, String> {

                public Reader() {}

                @Override
                public String apply(Injector injector, String step) {
                    return String.join("; ", injector.getInstance(Log.class).entries());
                }
            }
            """);

    // The reference holder read back as a relationship, with recording observers and a scenario.
    private static final JavaFileObject TIE_WATCH = TestCompiler.source("fixture.Watch", """
            package fixture;

            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.OnCreate;
            import be.imgn.ecs.OnDestroy;
            import be.imgn.ecs.OnRemove;
            import be.imgn.ecs.Read;
            import be.imgn.inject.Inject;

            public final class Watch {
                private final Log log;

                @Inject
                public Watch(Log log) {
                    this.log = log;
                }

                @OnCreate
                void created(@Read Tie tie, @EntityId long entity) {
                    log.add("create " + entity + " " + tie.knot);
                }

                @OnAdd
                void added(@Read Tie tie, @EntityId long entity) {
                    log.add("add Tie " + entity + " " + tie.knot);
                }

                @OnRemove
                void removed(@Read Tie tie, @EntityId long entity) {
                    log.add("remove Tie " + entity + " " + tie.knot);
                }

                @OnDestroy
                void destroyed(@Read Tie tie, @EntityId long entity) {
                    log.add("destroy " + entity + " " + tie.knot);
                }
            }
            """);
    private static final JavaFileObject TIE_READER = TestCompiler.source("fixture.Reader", """
            package fixture;

            import be.imgn.ecs.Engine;
            import be.imgn.inject.Injector;
            import java.util.function.BiFunction;

            public final class Reader implements BiFunction<Injector, String, String> {

                public Reader() {}

                @Override
                public String apply(Injector injector, String step) {
                    var world = injector.getInstance(Engine.class).world();
                    if (step.equals("log")) {
                        return String.join("; ", injector.getInstance(Log.class).entries());
                    }
                    var entity = Long.parseLong(step);
                    if (!world.isAlive(entity)) {
                        return "dead";
                    }
                    return world.has(entity, Tie.class) ? "tied" : "untied";
                }
            }
            """);

    @TempDir
    private Path directory;

    @Test
    void aSnapshotOfOneVersionLoadsIntoAnEvolvedVersionAndSkipsWhatItNoLongerHas() {
        var written = write();
        var reader = compile("v2", HEALTH_V2, RANK_V2, BADGE, LOG, HEALTH_WATCH, READER);

        var read = IsolatedFixture.isolated(List.of(reader), injector -> {
            var world = injector.getInstance(Engine.class).world();
            read(world, written.bytes());
            var scenario = IsolatedFixture.scenario("fixture.Reader");
            var handles = written.handles();
            var found = new ArrayList<String>();
            found.add(scenario.apply(injector, "health " + handles.get(0)));
            found.add(scenario.apply(injector, "health " + handles.get(1)));
            found.add(scenario.apply(injector, "badge " + handles.get(2)));
            found.add(scenario.apply(injector, "badge " + handles.get(3)));
            found.add(Boolean.toString(world.isAlive(handles.get(4))));
            found.add(Integer.toString(world.entityCount()));
            found.add(scenario.apply(injector, "log"));
            return found;
        });

        var handles = written.handles();
        // Points widened from int, shield at its initializer's value, armor skipped; ranks by name; Extra and Tie
        // skipped while their entities load; the load's add events seen by the evolved observers.
        assertThat(read)
                .containsExactly(
                        "7 10",
                        "9 10",
                        "MID",
                        "LOW",
                        "true",
                        "5",
                        "add Health " + handles.get(0) + " 7 10; add Health " + handles.get(1) + " 9 10; add Badge "
                                + handles.get(2) + " MID; add Badge " + handles.get(3) + " LOW");
    }

    @Test
    void anEnumConstantTheReaderNoLongerHasFailsTheLoadAndLeavesTheWorldAsItWas() throws IOException {
        var writer = compile("v1", HEALTH_V1, RANK_V1, BADGE, EXTRA, PLAIN_TIE, WRITER);
        var bytes = IsolatedFixture.isolated(List.of(writer), injector -> {
            var scenario = IsolatedFixture.scenario("fixture.Writer");
            assertThat(scenario.apply(injector, "populate")).isNotEmpty();
            assertThat(scenario.apply(injector, "high")).isNotEmpty();
            return snapshot(injector.getInstance(Engine.class).world());
        });
        var reader = compile("v2", HEALTH_V2, RANK_V2, BADGE, LOG, HEALTH_WATCH, READER);

        var withoutLoad = IsolatedFixture.isolated(List.of(reader), injector -> {
            var scenario = IsolatedFixture.scenario("fixture.Reader");
            var seed = scenario.apply(injector, "seed");
            return seed + " " + injector.getInstance(Engine.class).world().create();
        });
        var afterFailedLoad = IsolatedFixture.isolated(List.of(reader), injector -> {
            var world = injector.getInstance(Engine.class).world();
            var scenario = IsolatedFixture.scenario("fixture.Reader");
            var seed = scenario.apply(injector, "seed");
            var seeded = scenario.apply(injector, "health " + seed);
            var log = scenario.apply(injector, "log");
            assertThatThrownBy(() -> load(world, bytes))
                    .isInstanceOf(SnapshotFormatException.class)
                    .hasMessageContaining("HIGH");
            assertThat(world.entityCount()).isEqualTo(1);
            assertThat(scenario.apply(injector, "health " + seed)).isEqualTo(seeded);
            assertThat(scenario.apply(injector, "log")).isEqualTo(log);
            return seed + " " + world.create();
        });

        assertThat(afterFailedLoad).isEqualTo(withoutLoad);
    }

    @Test
    void aNarrowedFieldFailsTheLoadAndLeavesTheWorldAsItWas() {
        var written = write();
        var narrowed = compile("v3", HEALTH_V3, LOG, READER_V3);

        var outcome = IsolatedFixture.isolated(List.of(narrowed), injector -> {
            var world = injector.getInstance(Engine.class).world();
            assertThatThrownBy(() -> load(world, written.bytes()))
                    .isInstanceOf(SnapshotFormatException.class)
                    .hasMessageContaining("points");
            return world.entityCount() + " " + world.create();
        });
        var untouched = IsolatedFixture.isolated(List.of(narrowed), injector -> {
            var world = injector.getInstance(Engine.class).world();
            return world.entityCount() + " " + world.create();
        });

        assertThat(outcome).isEqualTo(untouched);
    }

    @Test
    void aDeadReferenceReadAsARemoveRelationshipDropsTheRelationshipAndKeepsTheEntity() {
        var written = write();
        var tied = written.handles().get(4);
        var reader = compile("remove", tie("REMOVE"), LOG, TIE_WATCH, TIE_READER);

        var read = IsolatedFixture.isolated(List.of(reader), injector -> {
            read(injector.getInstance(Engine.class).world(), written.bytes());
            var scenario = IsolatedFixture.scenario("fixture.Reader");
            return List.of(scenario.apply(injector, Long.toString(tied)), scenario.apply(injector, "log"));
        });

        // The entity keeps its creation; the relationship leaves without events, as a spawn's does with a dead target.
        assertThat(read).containsExactly("untied", "");
    }

    @Test
    void aDeadReferenceReadAsADestroySourceRelationshipDestroysTheSourceWithTheEventsOfASpawnWithADeadTarget() {
        var written = write();
        var tied = written.handles().get(4);
        var reader = compile("destroy", tie("DESTROY_SOURCE"), LOG, TIE_WATCH, TIE_READER);

        var read = IsolatedFixture.isolated(List.of(reader), injector -> {
            read(injector.getInstance(Engine.class).world(), written.bytes());
            var scenario = IsolatedFixture.scenario("fixture.Reader");
            return List.of(scenario.apply(injector, Long.toString(tied)), scenario.apply(injector, "log"));
        });

        assertThat(read).containsExactly("dead", "remove Tie " + tied + " 3; destroy " + tied + " 3");
    }

    private static JavaFileObject tie(String policy) {
        return TestCompiler.source("fixture.Tie", """
                package fixture;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.OnTargetDestroyed;
                import be.imgn.ecs.Relation;

                @Component
                @Relation(onTargetDestroyed = OnTargetDestroyed.%s)
                public class Tie {
                    @EntityRef
                    public long target;
                    public int knot;
                }
                """.formatted(policy));
    }

    // Writes the snapshot of the first version's populated world, with the handles of its entities.
    private Written write() {
        var writer = compile("v1", HEALTH_V1, RANK_V1, BADGE, EXTRA, PLAIN_TIE, WRITER);
        return IsolatedFixture.isolated(List.of(writer), injector -> {
            var handles = IsolatedFixture.scenario("fixture.Writer").apply(injector, "populate");
            var bytes = snapshot(injector.getInstance(Engine.class).world());
            var parsed = new ArrayList<Long>();
            for (var handle : handles.split(" ", -1)) {
                parsed.add(Long.parseLong(handle));
            }
            return new Written(bytes, List.copyOf(parsed));
        });
    }

    private Path compile(String name, JavaFileObject... sources) {
        var target = directory.resolve(name);
        if (target.toFile().isDirectory()) {
            return target;
        }
        var compilation = IsolatedFixture.compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, target);
    }

    private static byte[] snapshot(World world) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            world.writeSnapshot(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void load(World world, byte[] bytes) throws IOException {
        world.readSnapshot(new DataInputStream(new ByteArrayInputStream(bytes)));
    }

    private static void read(World world, byte[] bytes) {
        try {
            load(world, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Written {
        private final byte[] bytes;
        private final List<Long> handles;

        Written(byte[] bytes, List<Long> handles) {
            this.bytes = bytes;
            this.handles = handles;
        }

        byte[] bytes() {
            return bytes;
        }

        List<Long> handles() {
            return handles;
        }
    }
}

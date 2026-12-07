package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Engine composition: the layout hash of every descriptor, and the contribution's host type, member list, layout
/// uses, builds guards, lazy host and copied conditions.
class CompositionGenerationTest {

    private static final Pattern LAYOUT_HASH = Pattern.compile("LAYOUT_HASH = (0x[0-9a-f]{16}L);");

    // A field component, then one change at a time.
    private static final String FIELDS = "public class Probe { public float x; public int y; }";
    private static final List<String> FIELD_CHANGES = List.of(
            "public class Probe { public float x; public int y; public int z; }",
            "public class Probe { public float x; }",
            "public class Probe { public float x; public int z; }",
            "public class Probe extends Base { public float x; }\nclass Base { public int y; }",
            "public class Probe { public float x; public long y; }",
            "public abstract class Probe { public float x; public abstract int y(); public abstract void y(int y);"
                    + " }",
            "public class Probe { public float x; public int y; public long target; }",
            "public class Probe {}");

    // An accessor component, then one change at a time.
    private static final String ACCESSORS =
            "public interface Probe { float x(); void x(float x); int y(); void y(int y); }";
    private static final List<String> ACCESSOR_CHANGES = List.of(
            "public interface Probe { float x(); void x(float x); int y(); void y(int y); int z(); void z(int z);"
                    + " }",
            "public interface Probe { float x(); void x(float x); }",
            "public interface Probe { float x(); void x(float x); int z(); void z(int z); }",
            "public interface Probe extends Base { float x(); void x(float x); }\n"
                    + "interface Base { int y(); void y(int y); }",
            "public interface Probe { float x(); void x(float x); long y(); void y(long y); }",
            "public abstract class Probe { public abstract float x(); public abstract void x(float x);"
                    + " public int y; }");

    // A component with a handle in a field, then one change at a time.
    private static final String REFERENCES = "public class Probe { public long target; }";

    private static final JavaFileObject OWNER = source("example.Owner", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;
            import be.imgn.ecs.Relation;

            @Relation
            @Component
            public class Owner {
                @EntityRef
                public long target;
            }
            """);

    private static final JavaFileObject EARLY = source("example.Early", """
            package example;

            import be.imgn.ecs.PhaseAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @PhaseAnnotation(group = Simulation.class, before = Simulation.class)
            @Target(ElementType.METHOD)
            public @interface Early {}
            """);

    // A host whose members use components in every way a member can.
    private static final JavaFileObject EVERYTHING = source("example.Everything", """
            package example;

            import be.imgn.ecs.Changed;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.OnRemove;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.RelationStore;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.Without;
            import org.jspecify.annotations.Nullable;

            public final class Everything {
                @Simulation
                @With(Enemy.class)
                void move(Position position, @Nullable Velocity velocity) {}

                @Early
                @Changed(Health.class)
                void early(@Read Position position, @Read Store<Health> health) {}

                @Standalone
                void solo(@With(Enemy.class) @Without(Frozen.class) Query query, @Read RelationStore<Owner> owners) {}

                @OnAdd
                void added(Health health) {}

                @OnRemove(Enemy.class)
                void removed() {}
            }
            """);

    @Test
    void theLayoutHashIsTheSameInTwoCompilationsAndChangesWithEachChange() {
        assertThat(hash(FIELDS)).isEqualTo(hash(FIELDS));
        assertThat(hash(ACCESSORS)).isEqualTo(hash(ACCESSORS));
        // Layout order is by type, then by name: the order of declaration alone changes nothing.
        assertThat(hash("public class Probe { public int y; public float x; }")).isEqualTo(hash(FIELDS));
        var fields = hash(FIELDS);
        var accessors = hash(ACCESSORS);
        var hashes = new LinkedHashMap<String, Long>();
        hashes.put(FIELDS, fields);
        hashes.put(ACCESSORS, accessors);
        for (var change : FIELD_CHANGES) {
            assertThat(hash(change)).as(change).isNotEqualTo(fields);
            hashes.put(change, hash(change));
        }
        for (var change : ACCESSOR_CHANGES) {
            assertThat(hash(change)).as(change).isNotEqualTo(accessors);
            hashes.put(change, hash(change));
        }
        assertThat(hashes.values()).doesNotHaveDuplicates();
    }

    @Test
    void anEntityRefOrARelationChangesTheLayoutHash() {
        var plain = hash(REFERENCES);
        var field = hash(REFERENCES.replace("public long target", "@EntityRef public long target"));
        var relation = hash("@Relation " + REFERENCES.replace("public long target", "@EntityRef public long target"));
        var getter = hash("public interface Probe { long target(); void target(long target); }");
        var refGetter = hash("public interface Probe { @EntityRef long target(); void target(long target); }");
        assertThat(List.of(plain, field, relation)).doesNotHaveDuplicates();
        assertThat(getter).isNotEqualTo(refGetter);
    }

    @Test
    void theDescriptorReturnsItsConstant() {
        var compilation = compile(component(FIELDS));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "example.$Probe$$Component"))
                .contains("public static final long LAYOUT_HASH = ")
                .contains("""
                            @Override
                            public long layoutHash() {
                                return LAYOUT_HASH;
                            }
                        """);
    }

    @Test
    void theContributionListsEveryMemberAndEveryComponentItUses() {
        var compilation = compile(AspectFixtures.with(OWNER, EARLY, EVERYTHING));
        assertThat(compilation).succeeded().hadNoWarnings();
        var source = generated(compilation, "example.$Everything$$Systems");
        assertThat(source)
                .contains("public Class<?> hostType() {\n        return Everything.class;\n    }")
                .contains("members = List.of(info0, info1, info2, info3, info4);")
                .contains("info0 = new SystemInfo(\"example.Everything\", \"move\", 0, \"example.Simulation\", false,"
                        + " \"example.Position\", \"example.Velocity\").withGroupType(Simulation.class)")
                .contains("info1 = new SystemInfo(\"example.Everything\", \"early\", 1, \"example.Simulation\", false,"
                        + " \"example.Position\").withGroupType(Simulation.class)")
                .contains("info2 = new SystemInfo(\"example.Everything\", \"solo\", 2, null).withAccess(")
                .contains("info3 = new ObserverInfo(\"example.Everything\", \"added\", 3,")
                .contains("info4 = new ObserverInfo(\"example.Everything\", \"removed\", 4,");
        var uses = new ArrayList<String>();
        for (var use : List.of(
                "move Position",
                "move Velocity",
                "move Enemy",
                "early Position",
                "early Health",
                "solo Owner",
                "solo Enemy",
                "solo Frozen",
                "added Health",
                "removed Enemy")) {
            var method = use.substring(0, use.indexOf(' '));
            var component = use.substring(use.indexOf(' ') + 1);
            uses.add("new LayoutUse(\"" + method + "\", \"example." + component + "\", " + hash(compilation, component)
                    + ")");
        }
        assertThat(source)
                .contains("    public List<LayoutUse> layouts() {\n        return List.of(\n            "
                        + String.join(",\n            ", uses) + ");\n    }\n");
    }

    @Test
    void eachMemberIsCreatedInsideItsGuardAndTheHostIsTakenOnceWhenFirstNeeded() {
        var compilation = compile(AspectFixtures.with(OWNER, EARLY, EVERYTHING));
        assertThat(compilation).succeeded();
        var source = generated(compilation, "example.$Everything$$Systems");
        assertThat(source)
                .containsOnlyOnce("provider.get()")
                .contains("""
                            @Inject
                            public $Everything$$Systems(Provider<Everything> provider) {
                                this.provider = provider;
                        """)
                .contains("""
                            private Everything host() {
                                var host = instance;
                                if (host == null) {
                                    host = provider.get();
                                    instance = host;
                                }
                                return host;
                            }
                        """)
                .contains("""
                            @Override
                            public GeneratedSystem[] create(EngineContext context) {
                                var systems = new ArrayList<GeneratedSystem>(3);
                                if (context.builds(info0)) {
                                    int id0 = context.componentId("example.Position");
                                    int id1 = context.componentId("example.Velocity");
                                    systems.add(new $Everything$$move$$System(info0, host(), id0, id1));
                                }
                                if (context.builds(info1)) {
                                    int id0 = context.componentId("example.Position");
                                    int id1 = context.componentId("example.Health");
                                    var commands = context.commands(info1);
                        """)
                .contains("""
                            @Override
                            public GeneratedObserver[] observers(EngineContext context) {
                                var observers = new ArrayList<GeneratedObserver>(2);
                                if (context.builds(info3)) {
                                    int id0 = context.componentId("example.Health");
                                    observers.add(new $Everything$$added$$Observer(info3, host(), id0));
                                }
                        """);
        // Nothing is looked up outside a guard.
        var create = source.substring(source.indexOf("public GeneratedSystem[] create"));
        assertThat(create.indexOf("context.builds(info0)")).isLessThan(create.indexOf("context.componentId("));
    }

    @Test
    void aValueIsResolvedOnceByTheFirstBuiltMemberThatUsesIt() {
        var compilation = compile(ValueFixtures.with(source("example.Readers", """
                package example;

                public final class Readers {
                    @Simulation
                    void first(Position position, @RenderAlpha float alpha) {}

                    @Simulation
                    void second(Position position, @RenderAlpha float alpha) {}
                }
                """)));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "example.$Readers$$Systems"))
                .containsOnlyOnce("context.value(\"example.RenderAlpha\")")
                .contains("""
                            private $RenderAlpha$$Value value0(EngineContext context) {
                                var descriptor = value0;
                                if (descriptor == null) {
                                    descriptor = ($RenderAlpha$$Value) context.value("example.RenderAlpha");
                                    value0 = descriptor;
                                }
                                return descriptor;
                            }
                        """)
                .contains("systems.add(new $Readers$$first$$System(info0, host(), id0, value0(context).slot()));")
                .contains("systems.add(new $Readers$$second$$System(info1, host(), id0, value0(context).slot()));");
    }

    @Test
    void aComponentOfAnEarlierCompilationIsRecordedWithItsDescriptorsConstant(@TempDir Path classes) {
        var library = compile(SystemFixtures.POSITION, SystemFixtures.HEALTH);
        assertThat(library).succeeded();
        var position = hash(library, "Position");
        var compilation = compile(classPathOf(library, classes), SystemFixtures.SIMULATION, source("app.Host", """
                package app;

                import example.Position;
                import example.Simulation;

                public final class Host {
                    @Simulation
                    void move(Position position) {}
                }
                """));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "app.$Host$$Systems"))
                .contains("new LayoutUse(\"move\", \"example.Position\", " + position + ")");
    }

    @Test
    void aDescriptorWithoutLayoutHashIsHashedFromItsLayout(@TempDir Path classes) {
        var position = compile(SystemFixtures.POSITION);
        assertThat(position).succeeded();
        // A component compiled before layout hashes existed: its descriptor has its LAYOUT only.
        var marker = Fixtures.compileWithoutProcessor(
                source("example.Marker", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Marker {
                            public float x;
                        }
                        """), source("example.$Marker$$Component", """
                        package example;

                        public final class $Marker$$Component {
                            public static final String LAYOUT = "F x float FLOAT\\n";
                        }
                        """));
        assertThat(marker).succeeded();
        Fixtures.write(marker, classes);
        var compilation = compile(classPathOf(position, classes), SystemFixtures.SIMULATION, source("app.Host", """
                package app;

                import be.imgn.ecs.With;
                import example.Marker;
                import example.Position;
                import example.Simulation;

                public final class Host {
                    @Simulation
                    @With(Marker.class)
                    void move(Position position) {}
                }
                """));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "app.$Host$$Systems"))
                .contains("new LayoutUse(\"move\", \"example.Marker\", "
                        + LayoutHash.literal(LayoutHash.of(false, "F x float FLOAT\n")) + ")");
    }

    @Test
    void theHostsConditioningAnnotationsAreCopiedWithTheirValuesAndNoOther() {
        var compilation =
                compile(SystemFixtures.with(source("example.Marked", """
                        package example;

                        import java.lang.annotation.Retention;
                        import java.lang.annotation.RetentionPolicy;

                        @Retention(RetentionPolicy.RUNTIME)
                        public @interface Marked {}
                        """), source("example.DebugOverlay", """
                        package example;

                        import be.imgn.inject.ConditionalOnProperty;

                        @Marked
                        @ConditionalOnProperty(value = "game.debug", havingValue = "true")
                        public final class DebugOverlay {
                            @Render
                            void draw(Position position) {}
                        }
                        """)));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "example.$DebugOverlay$$Systems"))
                .contains("@ConditionalOnProperty(value = \"game.debug\", havingValue = \"true\")")
                .doesNotContain("@Marked");
    }

    @Test
    void generatedClassesDeclareOnlyFinalStaticFieldsOfImmutableTypes() {
        var compilation = compile(AspectFixtures.with(OWNER, EARLY, EVERYTHING));
        assertThat(compilation).succeeded();
        var declaration =
                Pattern.compile("^\\s*(?:(?:public|protected|private)\\s+)?static\\s+([^(=;]+?)\\s+\\w+\\s*[=;]");
        var allowed = Pattern.compile(
                "final (?:long|int|boolean|String|VarHandle|List<SerializedField>|byte|short|char|float|double)");
        var found = 0;
        for (var file : compilation.generatedSourceFiles()) {
            for (var line : content(file).lines().toList()) {
                var matcher = declaration.matcher(line);
                if (matcher.find()) {
                    found++;
                    assertThat(matcher.group(1))
                            .as(file.getName() + ": " + line)
                            .matches(allowed);
                }
            }
        }
        assertThat(found).isPositive();
    }

    // The layout hash of a component of the example package, from its generated descriptor.
    private static long hash(String declaration) {
        var compilation = compile(component(declaration));
        assertThat(compilation).as(declaration).succeeded();
        var literal = hash(compilation, "Probe");
        return Long.parseUnsignedLong(literal.substring(2, literal.length() - 1), 16);
    }

    // The LAYOUT_HASH literal of the descriptor of example.<component> in a compilation.
    private static String hash(Compilation compilation, String component) {
        var matcher = LAYOUT_HASH.matcher(generated(compilation, "example.$" + component + "$$Component"));
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private static JavaFileObject component(String declaration) {
        return source("example.Probe", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.Relation;

                @Component
                %s
                """.formatted(declaration));
    }

    private static String content(JavaFileObject file) {
        try {
            return file.getCharContent(true).toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void aGroupTheHostCannotNameIsLoadedByName() {
        var group = source("example.phases.Sim", """
                package example.phases;

                import be.imgn.ecs.GroupingAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @GroupingAnnotation
                @Target(ElementType.METHOD)
                @interface Sim {}
                """);
        var phase = source("example.phases.PreSim", """
                package example.phases;

                import be.imgn.ecs.PhaseAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @PhaseAnnotation(group = Sim.class, before = Sim.class)
                @Target(ElementType.METHOD)
                public @interface PreSim {}
                """);
        var host = source("example.Ticker", """
                package example;

                import example.phases.PreSim;

                public class Ticker {
                    @PreSim
                    void tick() {}
                }
                """);
        var compilation = compile(group, phase, host);
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "example.$Ticker$$Systems"))
                .contains(".withGroupTypeFrom($Ticker$$Systems.class.getClassLoader())")
                .doesNotContain("withGroupType(");
    }
}

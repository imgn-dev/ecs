package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Echo;
import be.imgn.ecs.tests.components.Exploding;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.ecs.tests.observers.Ledger;
import be.imgn.ecs.tests.observers.Vigil;
import be.imgn.gaia.processing.testing.TestCompiler;
import be.imgn.inject.Injector;
import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// Provided values consumed by observers: read once per batch, `null` before the first provision for a `@Nullable`
/// consumer and an [IllegalStateException] for the others, no event raised by a provider, and a value recompiled
/// with another type failing engine build for its observer consumer.
class ObserverValuesTest {

    private static final JavaFileObject MARK = TestCompiler.source("fixture.Mark", """
            package fixture;

            import be.imgn.ecs.Component;

            @Component
            public interface Mark {}
            """);
    private static final JavaFileObject ARENA = TestCompiler.source("fixture.Arena", """
            package fixture;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation
            @Target(ElementType.METHOD)
            public @interface Arena {}
            """);

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Ledger ledger = injector.getInstance(Ledger.class);
    private final SystemGroup vigil = engine.systems(Vigil.class);

    @TempDir
    private Path directory;

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aNullableObserverConsumerReadsNullBeforeTheFirstProvisionAndTheValueAfter() {
        var entity = world.create();
        world.add(entity, locus(3));
        world.add(entity, Exploding.class);
        world.remove(entity, Exploding.class);

        vigil.tick(1);
        world.add(entity, Exploding.class);

        // The tick drifted the entity one unit to the right.
        assertThat(ledger.entries("boom ")).containsExactly("boom 3.0 unheard", "boom 4.0 heard at 1.0");
    }

    @Test
    void aNonNullableObserverConsumerOfAnUnprovidedValueThrowsUntilItIsProvided() {
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, Echo.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("be.imgn.ecs.tests.observers.ListenerPosition");

        world.remove(entity, Echo.class);
        vigil.tick(1);
        vigil.tick(1);
        world.add(entity, Echo.class);
        assertThat(ledger.entries("echo ")).containsExactly("echo 2.0");
    }

    @Test
    void aProviderChangingItsValueEveryTickRaisesNoObserverEvent() {
        var entity = world.create();
        world.add(entity, locus(0));
        ledger.clear();

        for (var i = 0; i < 5; i++) {
            vigil.tick(1);
        }

        assertThat(ledger.entries()).noneMatch(entry -> entry.startsWith("boom ") || entry.startsWith("echo "));
    }

    @Test
    void aValueRecompiledWithAnotherTypeFailsEngineBuildForItsObserverConsumer() {
        var original = compile("base", List.of(), MARK, value("float"));
        var consumer = compile("consumer", List.of(original), TestCompiler.source("fixture.c.C", """
                package fixture.c;

                import be.imgn.ecs.OnAdd;
                import fixture.*;

                public final class C {
                    @OnAdd(Mark.class)
                    void heard(@Level float level) {}
                }
                """));
        var recompiled = compile("recompiled", List.of(), MARK, ARENA, value("int"));
        var provider = compile("provider", List.of(recompiled), TestCompiler.source("fixture.p.P", """
                package fixture.p;

                import fixture.*;

                public final class P {
                    @Arena
                    @Level
                    int level() {
                        return 1;
                    }
                }
                """));

        IsolatedFixture.run(
                List.of(recompiled, provider, consumer),
                isolated -> assertThatThrownBy(() -> isolated.getInstance(Engine.class))
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("fixture.c.C#heard")
                        .hasMessageContaining("fixture.Level"));
    }

    private static JavaFileObject value(String type) {
        return TestCompiler.source("fixture.Level", """
                package fixture;

                import be.imgn.ecs.ValueAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @ValueAnnotation(%s.class)
                @Target({ElementType.METHOD, ElementType.PARAMETER})
                public @interface Level {}
                """.formatted(type));
    }

    private Path compile(String name, List<Path> classPath, JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(classPath, sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return IsolatedFixture.write(compilation, directory.resolve(name));
    }

    private Locus locus(float x) {
        var locus = world.newValue(Locus.class);
        locus.x(x);
        return locus;
    }
}

package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compileWithoutProcessor;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.Fixtures.write;
import static be.imgn.ecs.processor.PhaseFixtures.phaseText;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The checks of phase annotations, of the retention of group, phase and aspect annotations, and of phases read from
/// class files.
class PhaseErrorsTest {

    private static final JavaFileObject PRE_RENDER =
            PhaseFixtures.phase("PreRender", "group = Render.class, before = Render.class");

    // A phase of the example package with the elements of its @PhaseAnnotation; the error is expected on the line of
    // its @PhaseAnnotation.
    private static void assertPhaseError(String message, String name, String elements) {
        var text = phaseText(name, elements);
        assertOneError(
                message, text, "@PhaseAnnotation", PhaseFixtures.with(PRE_RENDER, source("example." + name, text)));
    }

    @Test
    void noEntry() {
        assertPhaseError(
                "@Lonely orders nothing: give it a before or an after entry, naming its group @Update or another of its"
                        + " phases",
                "Lonely",
                "group = Update.class");
    }

    @Test
    void groupThatIsNotAGroup() {
        assertPhaseError(
                "The group of @Odd, @Target, is not a group annotation: name an annotation marked @GroupingAnnotation",
                "Odd",
                "group = Target.class, before = Update.class");
    }

    @Test
    void groupThatIsAPhase() {
        assertPhaseError(
                "The group of @Odd, @PreUpdate, is a phase: name an annotation marked @GroupingAnnotation",
                "Odd",
                "group = PreUpdate.class, before = Update.class");
    }

    @Test
    void entryNamingAPhaseOfAnotherGroup() {
        assertPhaseError(
                "@Misplaced has @PreRender in its after, a phase of @Render: name its group @Update or one of its"
                        + " phases",
                "Misplaced",
                "group = Update.class, after = PreRender.class");
    }

    @Test
    void entryNamingAnotherGroup() {
        assertPhaseError(
                "@Misplaced has @Render in its after, another group: name its group @Update or one of its phases",
                "Misplaced",
                "group = Update.class, after = Render.class");
    }

    @Test
    void entryNamingNeitherGroupNorPhase() {
        assertPhaseError(
                "@Misplaced has @Target in its before, which is neither a group nor a phase: name its group @Update or"
                        + " one of its phases",
                "Misplaced",
                "group = Update.class, before = Target.class");
    }

    @Test
    void groupAndPhaseAtOnce() {
        var text = """
                package example;

                import be.imgn.ecs.GroupingAnnotation;
                import be.imgn.ecs.PhaseAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @GroupingAnnotation
                @PhaseAnnotation(group = Update.class, before = Update.class)
                @Target(ElementType.METHOD)
                public @interface Both {}
                """;
        assertOneError(
                "@Both is marked both @GroupingAnnotation and @PhaseAnnotation: an annotation is a group or a phase of"
                        + " one, so keep one",
                text,
                "@PhaseAnnotation",
                PhaseFixtures.with(source("example.Both", text)));
    }

    @Test
    void cycleOfTwoPhases() {
        var text = phaseText("A", "group = Update.class, before = B.class");
        assertOneError(
                "The phases of @Update form a cycle: @A -> @B -> @A: remove or change one of their before or after"
                        + " entries",
                text,
                "@PhaseAnnotation",
                PhaseFixtures.with(
                        source("example.A", text), PhaseFixtures.phase("B", "group = Update.class, before = A.class")));
    }

    @Test
    void cycleOfThreePhasesThroughTheMainPhase() {
        var text = phaseText("A", "group = Update.class, before = Update.class, after = B.class");
        assertOneError(
                "The phases of @Update form a cycle: @A -> @Update -> @B -> @A",
                text,
                "@PhaseAnnotation",
                PhaseFixtures.with(
                        source("example.A", text),
                        PhaseFixtures.phase("B", "group = Update.class, after = Update.class")));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void sourceRetentionOnAGroup(boolean used) {
        assertSourceRetention(used, """
                package example;

                import be.imgn.ecs.GroupingAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Retention;
                import java.lang.annotation.RetentionPolicy;
                import java.lang.annotation.Target;

                @GroupingAnnotation
                @Retention(RetentionPolicy.SOURCE)
                @Target(ElementType.METHOD)
                public @interface Hidden {}
                """, "@Hidden\n    void a() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void sourceRetentionOnAPhase(boolean used) {
        assertSourceRetention(used, """
                package example;

                import be.imgn.ecs.PhaseAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Retention;
                import java.lang.annotation.RetentionPolicy;
                import java.lang.annotation.Target;

                @PhaseAnnotation(group = Update.class, after = Update.class)
                @Retention(RetentionPolicy.SOURCE)
                @Target(ElementType.METHOD)
                public @interface Hidden {}
                """, "@Hidden\n    void a() {}");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void sourceRetentionOnAnAspect(boolean used) {
        assertSourceRetention(used, """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Retention;
                import java.lang.annotation.RetentionPolicy;
                import java.lang.annotation.Target;

                @AspectAnnotation(with = Enemy.class)
                @Retention(RetentionPolicy.SOURCE)
                @Target(ElementType.METHOD)
                public @interface Hidden {}
                """, "@Update\n    @Hidden\n    void a(Position position) {}");
    }

    private static void assertSourceRetention(boolean used, String annotation, String system) {
        var sources = used
                ? PhaseFixtures.with(
                        source("example.Hidden", annotation),
                        source(
                                "example.User",
                                "package example;\n\npublic final class User {\n    " + system + "\n}\n"))
                : PhaseFixtures.with(source("example.Hidden", annotation));
        assertOneError(
                "@Hidden has SOURCE retention, so other modules cannot see it on their class path: remove"
                        + " @Retention(SOURCE), or use CLASS",
                annotation,
                "@Retention",
                sources);
    }

    @Test
    void phaseFromAClassFileWithoutDescriptor(@TempDir Path directory) {
        var library = compileWithoutProcessor(
                PhaseFixtures.UPDATE, PhaseFixtures.phase("Late", "group = Update.class, after = Update.class"));
        assertThat(library).succeeded();
        var text = """
                package app;

                import example.Late;

                public final class Host {
                    @Late
                    void a() {}
                }
                """;
        assertOneError(
                classPathOf(library, directory),
                "The phase @Late has no descriptor, $Late$$Phase: compile it with ecs-processor",
                text,
                "@Late",
                source("app.Host", text));
    }

    @Test
    void phaseFromAClassFileWhoseGroupIsNoLongerAGroup(@TempDir Path phases, @TempDir Path groups) {
        var library = Fixtures.compile(
                PhaseFixtures.UPDATE, PhaseFixtures.phase("Late", "group = Update.class, after = Update.class"));
        assertThat(library).succeeded();
        var recompiled = compileWithoutProcessor(source("example.Update", """
                package example;

                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @Target(ElementType.METHOD)
                public @interface Update {}
                """));
        assertThat(recompiled).succeeded();
        var options = new ArrayList<>(Fixtures.OPTIONS);
        options.add("-classpath");
        options.add(write(recompiled, groups)
                + File.pathSeparator
                + write(library, phases)
                + File.pathSeparator
                + System.getProperty("java.class.path"));
        var text = """
                package app;

                import example.Late;

                public final class Host {
                    @Late
                    void a() {}
                }
                """;
        assertOneError(
                options,
                "The phase @Late cannot place a: its group is not a @GroupingAnnotation, or it is marked both a group"
                        + " and a phase; recompile @Late",
                text,
                "@Late",
                source("app.Host", text));
    }
}

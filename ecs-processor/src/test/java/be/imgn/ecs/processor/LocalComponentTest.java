package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import org.junit.jupiter.api.Test;

class LocalComponentTest {

    @Test
    void localClass() {
        var text = """
                package example;

                import be.imgn.ecs.Component;

                public class Holder {
                    void method() {
                        @Component
                        class Local {
                            public int value;
                        }
                    }
                }
                """;
        assertOneError("A local class cannot be a component", text, "class Local", source("example.Holder", text));
    }

    @Test
    void localClassInALambdaInAnInitializer() {
        var text = """
                package example;

                import be.imgn.ecs.Component;

                public class Holder {
                    static final Runnable TASK = () -> {
                        @Component
                        interface Local {
                            int value();

                            void value(int value);
                        }
                    };
                }
                """;
        assertOneError("A local class cannot be a component", text, "interface Local", source("example.Holder", text));
    }

    @Test
    void anonymousImplementationOfAComponentBesideAHost() {
        // A local class scan must never attribute a class early: the anonymous class here would then get a symbol
        // that outlives the round and leaves a reference to Holder$1 the compiler cannot resolve.
        var compilation = compile(with(source("example.Holder", """
                package example;

                public class Holder {
                    @Simulation
                    void move(Position position) {}

                    static Position origin() {
                        return new Position() {
                            private float x;
                            private float y;

                            @Override
                            public float x() {
                                return x;
                            }

                            @Override
                            public void x(float x) {
                                this.x = x;
                            }

                            @Override
                            public float y() {
                                return y;
                            }

                            @Override
                            public void y(float y) {
                                this.y = y;
                            }
                        };
                    }
                }
                """)));

        assertThat(compilation).succeeded().hadNoWarnings();
    }

    @Test
    void anonymousClassIsRejectedByJavac() {
        var text = """
                package example;

                import be.imgn.ecs.Component;

                public class Holder {
                    Object value = new @Component Object() {};
                }
                """;
        var compilation = compile(source("example.Holder", text));

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("not applicable").onLine(lineOf(text, "new @Component"));
    }
}

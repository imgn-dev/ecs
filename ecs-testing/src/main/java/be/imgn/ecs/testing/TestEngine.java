package be.imgn.ecs.testing;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.inject.Injector;
import be.imgn.inject.TypeLiteral;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/// An engine built over an injector of its own for a test, closed with it.
///
/// [#builder()] keeps only the hosts and groups a test names: the others' systems and observers are not built, and
/// a host none of whose members is built is never created. Inject checks every binding when the injector is
/// created, so the dependencies of every host on the path must still be bound, filtered or not. Assertions on the
/// engine's world start from [EcsAssertions#assertThat(TestEngine)].
///
/// The test engine is used from one thread, like the engine it holds.
public final class TestEngine implements AutoCloseable {

    private final Injector injector;
    private final Engine engine;
    private final Map<Aspect, Query> queries = new HashMap<>();
    private @Nullable Map<Class<?>, ComponentDescriptor> descriptors;
    private boolean closed;

    private TestEngine(Injector injector, Engine engine) {
        this.injector = injector;
        this.engine = engine;
    }

    /// Returns a new builder, over a new injector builder and [EngineConfig#defaults()].
    ///
    /// @return a new builder
    public static Builder builder() {
        return new Builder();
    }

    /// Returns the engine.
    ///
    /// @return the engine
    public Engine engine() {
        return engine;
    }

    /// Returns the engine's world.
    ///
    /// @return the world
    public World world() {
        return engine.world();
    }

    /// Returns the injector the engine was built from, to reach hosts and other beans.
    ///
    /// @return the injector
    public Injector injector() {
        return injector;
    }

    /// Ticks a group once: `engine().systems(group).tick(delta)`.
    ///
    /// @param group the group annotation
    /// @param delta the tick's delta
    /// @throws IllegalArgumentException as [Engine#systems(Class)] and [be.imgn.ecs.SystemGroup#tick(float)] do
    public void tick(Class<? extends Annotation> group, float delta) {
        engine.systems(group).tick(delta);
    }

    /// Closes the engine, stopping its workers, then the injector; a second call does nothing.
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            engine.close();
        } finally {
            injector.close();
        }
    }

    // One query per aspect, kept as long as the test engine: each world query lives as long as its world.
    Query query(Aspect aspect) {
        requireNonNull(aspect, "aspect");
        var query = queries.get(aspect);
        if (query == null) {
            query = world().query(aspect);
            queries.put(aspect, query);
        }
        return query;
    }

    // Whether a component stores nothing; IAE for a class that is no component of the world.
    boolean isTag(Class<?> component) {
        var known = descriptors;
        if (known == null) {
            known = new HashMap<>();
            for (var descriptor : injector.getInstance(new TypeLiteral<Set<ComponentDescriptor>>() {})) {
                known.put(descriptor.type(), descriptor);
            }
            descriptors = known;
        }
        var descriptor = known.get(component);
        if (descriptor == null) {
            throw new IllegalArgumentException(component.getName() + " is not a component of the world");
        }
        return descriptor.columnCount() == 0;
    }

    /// Builds a [TestEngine] over [Injector#builder()].
    ///
    /// The engine configuration is bound once, at [#build()], from [#config(EngineConfig)] with the [#hosts] and
    /// [#groups(Set)] filters ANDed in.
    public static final class Builder {

        private final Injector.Builder injector = Injector.builder();
        private EngineConfig config = EngineConfig.defaults();
        private @Nullable Set<Class<?>> hosts;
        private @Nullable Set<Class<? extends Annotation>> groups;

        private Builder() {}

        /// Binds a bean, as [Injector.Builder#bind(Class, Object)] does, replacing any binding of the type.
        ///
        /// @param <T> the bound type
        /// @param type the bound type
        /// @param instance the instance
        /// @return this builder
        /// @throws NullPointerException if `type` or `instance` is `null`
        /// @throws IllegalArgumentException if `type` is [EngineConfig]: use [#config(EngineConfig)]
        public <T> Builder bind(Class<T> type, T instance) {
            requireNonNull(type, "type");
            requireNonNull(instance, "instance");
            checkArgument(
                    type != EngineConfig.class,
                    "EngineConfig is bound by the test engine: use config(EngineConfig), which hosts and groups"
                            + " filter");
            injector.bind(type, instance);
            return this;
        }

        /// Sets a property the injector's conditions read, as [Injector.Builder#property(String, String)] does.
        ///
        /// A condition such as `@ConditionalOnProperty` reads this injector's properties first, then the
        /// system property of the same name, so two test engines in one JVM can differ by condition. A later
        /// value for a name replaces an earlier one.
        ///
        /// @param name the property name
        /// @param value the property value
        /// @return this builder
        /// @throws NullPointerException if `name` or `value` is `null`
        public Builder property(String name, String value) {
            injector.property(requireNonNull(name, "name"), requireNonNull(value, "value"));
            return this;
        }

        /// Sets several properties the injector's conditions read, as [#property(String, String)] does for each.
        ///
        /// @param properties the properties by name
        /// @return this builder
        /// @throws NullPointerException if `properties`, one of its names or one of its values is `null`; no
        ///     property is set then
        public Builder properties(Map<String, String> properties) {
            injector.properties(requireNonNull(properties, "properties"));
            return this;
        }

        /// Sets the engine configuration; [EngineConfig#defaults()] if never called.
        ///
        /// @param config the configuration
        /// @return this builder
        /// @throws NullPointerException if `config` is `null`
        public Builder config(EngineConfig config) {
            this.config = requireNonNull(config, "config");
            return this;
        }

        /// Keeps the systems and observers of these hosts only, ANDed with the configuration's host filter.
        ///
        /// A host none of whose members is built is never created, but its dependencies must still be bound.
        ///
        /// @param hosts the host classes
        /// @return this builder
        /// @throws NullPointerException if `hosts` or one of them is `null`
        public Builder hosts(Class<?>... hosts) {
            this.hosts = Set.copyOf(Arrays.asList(hosts));
            return this;
        }

        /// Keeps the systems of these groups only (a phase system by its group), ANDed with the configuration's
        /// group filter; standalone systems and observers are kept by host only.
        ///
        /// @param groups the group annotations
        /// @return this builder
        /// @throws NullPointerException if `groups` or one of them is `null`
        public Builder groups(Set<Class<? extends Annotation>> groups) {
            this.groups = Set.copyOf(groups);
            return this;
        }

        /// Creates the injector and the engine; the injector is closed again if building the engine fails.
        ///
        /// @return the test engine
        public TestEngine build() {
            var built = config;
            var keptHosts = hosts;
            if (keptHosts != null) {
                built = built.hostFilter(keptHosts::contains);
            }
            var keptGroups = groups;
            if (keptGroups != null) {
                built = built.groupFilter(keptGroups::contains);
            }
            injector.bind(EngineConfig.class, built);
            var created = injector.build();
            var done = false;
            try {
                var test = new TestEngine(created, created.getInstance(Engine.class));
                done = true;
                return test;
            } finally {
                if (!done) {
                    created.close();
                }
            }
        }
    }
}

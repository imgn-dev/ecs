package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import java.lang.annotation.Annotation;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The metadata of a system, reported to the engine by its generated class. Immutable.
///
/// @since 0.1.0
public final class SystemInfo extends MemberInfo {

    private final @Nullable String group;
    private final boolean flush;
    private final List<String> components;
    private final AspectNames aspect;
    private final Placement placement;

    /// Creates a system's metadata.
    ///
    /// @param host the host class's binary name
    /// @param method the system method's name
    /// @param declarationIndex the method's index among the host's members, in declaration order
    /// @param group the binary name of the system's group annotation, or `null` for a `@Standalone` system
    /// @param components the binary names of the component parameters' types, in parameter order
    /// @throws NullPointerException if an argument other than `group`, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative
    /// @since 0.1.0
    public SystemInfo(String host, String method, int declarationIndex, @Nullable String group, String... components) {
        this(host, method, declarationIndex, group, false, components);
    }

    /// Creates the metadata of a system that may be annotated `@Flush`, whose aspect is its component parameters
    /// until [#withAspect(String\[\], String\[\], String\[\])] sets another.
    ///
    /// @param host the host class's binary name
    /// @param method the system method's name
    /// @param declarationIndex the method's index among the host's members, in declaration order
    /// @param group the binary name of the system's group annotation, or `null` for a `@Standalone` system
    /// @param flush whether the method is annotated `@Flush`
    /// @param components the binary names of the component parameters' types, in parameter order
    /// @throws NullPointerException if an argument other than `group`, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative, or if a standalone system is `@Flush`
    /// @since 0.1.0
    public SystemInfo(
            String host,
            String method,
            int declarationIndex,
            @Nullable String group,
            boolean flush,
            String... components) {
        super(host, method, declarationIndex);
        checkArgument(group != null || !flush, "A standalone system cannot be @Flush: %s#%s", host, method);
        this.group = group;
        this.flush = flush;
        this.components = List.of(components);
        aspect = new AspectNames(this.components, List.of(), List.of(), List.of(), List.of());
        placement = new Placement(group, 0f, List.of(), SystemAccess.DEFAULT, null);
    }

    private SystemInfo(SystemInfo info, AspectNames aspect, Placement placement) {
        super(info.host(), info.method(), info.declarationIndex());
        group = info.group;
        flush = info.flush;
        components = info.components;
        this.aspect = aspect;
        this.placement = placement;
    }

    /// Returns a copy of this metadata with an aspect, which selects the tables the system runs on: every component
    /// of `all`, none of `none`, and one of `any` when it is not empty.
    ///
    /// Without it, a system's aspect is its component parameters. With `@Nullable` component parameters, which are
    /// among [#components()] but not required, or aspect annotations, the generated contribution sets the aspect.
    ///
    /// @param all the binary names of the required components: the component parameters' types, except
    /// `@Nullable` ones, and the method's required components
    /// @param none the binary names of the excluded components
    /// @param any the binary names of the alternatives, of which an entity needs one; empty if there are none
    /// @return a copy with that aspect
    /// @throws NullPointerException if an array, or one of its elements, is `null`
    /// @since 0.1.0
    public SystemInfo withAspect(String[] all, String[] none, String[] any) {
        return new SystemInfo(
                this,
                new AspectNames(List.of(all), List.of(none), List.of(any), aspect.changed(), aspect.added()),
                placement);
    }

    /// Returns a copy of this metadata with change filters: the method's `@Changed` and `@Added` lists.
    /// Their components are already in the aspect's required set, which
    /// [#withAspect(String\[\], String\[\], String\[\])] gives.
    ///
    /// @param changed the binary names of the `@Changed` components, of which one must have changed; empty if none
    /// @param added the binary names of the `@Added` components, of which one must have been added; empty if none
    /// @return a copy with those filters
    /// @throws NullPointerException if an array, or one of its elements, is `null`
    /// @since 0.1.0
    public SystemInfo withChanges(String[] changed, String[] added) {
        return new SystemInfo(
                this,
                new AspectNames(aspect.all(), aspect.none(), aspect.any(), List.of(changed), List.of(added)),
                placement);
    }

    /// Returns a copy of this metadata in a phase of its group. Without it, a system is in its group's main phase.
    ///
    /// @param phase the binary name of the system's phase annotation, or of its group annotation for the main phase
    /// @return a copy in that phase
    /// @throws NullPointerException if `phase` is `null`
    /// @throws IllegalStateException if the system is standalone
    /// @since 0.1.0
    public SystemInfo withPhase(String phase) {
        requireNonNull(phase, "phase");
        checkState(group != null, "A standalone system has no phase: %s", this);
        return new SystemInfo(
                this,
                aspect,
                new Placement(
                        phase,
                        placement.interval(),
                        placement.constraints(),
                        placement.access(),
                        placement.groupType()));
    }

    /// Returns a copy of this metadata with an interval: the system runs at most once per tick, once that much time
    /// has accumulated. Without it, a system runs on every tick.
    ///
    /// @param interval the interval, in units of the tick delta
    /// @return a copy with that interval
    /// @throws IllegalArgumentException if `interval` is not positive and finite
    /// @since 0.1.0
    public SystemInfo withInterval(float interval) {
        checkArgument(
                interval > 0f && interval <= Float.MAX_VALUE, "interval must be positive and finite: %s", interval);
        return new SystemInfo(
                this,
                aspect,
                new Placement(
                        placement.phase(),
                        interval,
                        placement.constraints(),
                        placement.access(),
                        placement.groupType()));
    }

    /// Returns a copy of this metadata with ordering constraints, from the method's `@Before` and `@After`
    /// annotations. Without it, a system has none.
    ///
    /// @param constraints the constraints, in declaration order
    /// @return a copy with those constraints
    /// @throws NullPointerException if the array, or one of its elements, is `null`
    /// @throws IllegalStateException if the system is standalone and `constraints` is not empty
    /// @since 0.1.0
    public SystemInfo withConstraints(OrderingConstraint... constraints) {
        checkState(group != null || constraints.length == 0, "A standalone system cannot be ordered: %s", this);
        return new SystemInfo(
                this,
                aspect,
                new Placement(
                        placement.phase(),
                        placement.interval(),
                        List.of(constraints),
                        placement.access(),
                        placement.groupType()));
    }

    /// Returns the binary name of the system's group annotation.
    ///
    /// @return the group annotation's binary name, or `null` for a `@Standalone` system
    /// @since 0.1.0
    public @Nullable String group() {
        return group;
    }

    /// Tells whether the system is annotated `@Flush`: the engine applies the structural changes recorded so far in
    /// the tick right after it runs.
    ///
    /// @return `true` if the method is annotated `@Flush`
    /// @since 0.1.0
    public boolean flush() {
        return flush;
    }

    /// Returns the binary names of the component parameters' types.
    ///
    /// @return the component types' binary names, in parameter order, `@Nullable` ones included; unmodifiable
    /// @since 0.1.0
    public List<String> components() {
        return components;
    }

    /// Returns the binary names of the components the system requires.
    ///
    /// @return the required components' binary names; unmodifiable
    /// @since 0.1.0
    public List<String> all() {
        return aspect.all();
    }

    /// Returns the binary names of the components the system excludes.
    ///
    /// @return the excluded components' binary names; unmodifiable
    /// @since 0.1.0
    public List<String> none() {
        return aspect.none();
    }

    /// Returns the binary names of the alternatives, of which an entity needs one when there are any.
    ///
    /// @return the alternatives' binary names; unmodifiable
    /// @since 0.1.0
    public List<String> any() {
        return aspect.any();
    }

    /// Returns the binary names of the method's `@Changed` components: an entity passes when any of them changed.
    ///
    /// @return the components' binary names, empty without the annotation; unmodifiable
    /// @since 0.1.0
    public List<String> changed() {
        return aspect.changed();
    }

    /// Returns the binary names of the method's `@Added` components: an entity passes when any of them was added.
    /// Both lists must pass when both are present.
    ///
    /// @return the components' binary names, empty without the annotation; unmodifiable
    /// @since 0.1.0
    public List<String> added() {
        return aspect.added();
    }

    /// Returns the binary name of the system's phase.
    ///
    /// @return the phase annotation's binary name, the group annotation's for the main phase, or `null` for a
    /// `@Standalone` system
    /// @since 0.1.0
    public @Nullable String phase() {
        return placement.phase();
    }

    /// Returns the system's interval.
    ///
    /// @return the interval, in units of the tick delta; `0` for a system that runs on every tick
    /// @since 0.1.0
    public float interval() {
        return placement.interval();
    }

    /// Returns the system's ordering constraints.
    ///
    /// @return the constraints, in declaration order; unmodifiable
    /// @since 0.1.0
    public List<OrderingConstraint> constraints() {
        return placement.constraints();
    }

    /// Returns a copy of this metadata with the system's access: the components and resources it reads and writes,
    /// and its parallelism declarations, from its signature and its `@Reads`, `@Writes` and `@Parallel`
    /// annotations. The generated contribution chains it last. Without it, a system has the default access:
    /// [SystemAccess#DEFAULT].
    ///
    /// @param access the system's access
    /// @return a copy with that access
    /// @throws NullPointerException if `access` is `null`
    /// @since 0.1.0
    public SystemInfo withAccess(SystemAccess access) {
        requireNonNull(access, "access");
        return new SystemInfo(
                this,
                aspect,
                new Placement(
                        placement.phase(),
                        placement.interval(),
                        placement.constraints(),
                        access,
                        placement.groupType()));
    }

    /// Returns the system's access, read once when the engine is built. The engine adds the access of provided
    /// values itself.
    ///
    /// @return the access; [SystemAccess#DEFAULT] unless [#withAccess(SystemAccess)] set another
    /// @since 0.1.0
    public SystemAccess access() {
        return placement.access();
    }

    /// Returns a copy of this metadata with its group's class literal, which an `EngineConfig` group filter is given.
    /// The generated contribution chains it right after the constructor, on every grouped system; for a system in a
    /// phase, it is the group the phase names.
    ///
    /// @param groupType the group annotation
    /// @return a copy with that group type
    /// @throws NullPointerException if `groupType` is `null`
    /// @throws IllegalStateException if the system is standalone
    /// @throws IllegalArgumentException if `groupType`'s binary name is not [#group()]
    /// @since 0.1.0
    public SystemInfo withGroupType(Class<? extends Annotation> groupType) {
        requireNonNull(groupType, "groupType");
        var group = this.group;
        checkState(group != null, "A standalone system has no group: %s", this);
        checkArgument(
                groupType.getName().equals(group),
                "groupType %s is not the group of %s, %s",
                groupType.getName(),
                this,
                group);
        return new SystemInfo(
                this,
                aspect,
                new Placement(
                        placement.phase(),
                        placement.interval(),
                        placement.constraints(),
                        placement.access(),
                        groupType));
    }

    /// Returns a copy of this metadata with its group's type, loaded by name through `loader`. The generated
    /// contribution chains it instead of [#withGroupType(Class)] when the group is not accessible from the
    /// host's package or module, such as a package-private group whose public phase the host uses: a class
    /// literal would not compile there, while loading a class by name needs no access.
    ///
    /// @param loader the loader of the generated contribution; `null` for the bootstrap loader
    /// @return a copy with that group type
    /// @throws IllegalStateException if the system is standalone, or if the group cannot be loaded or is not an
    /// annotation type
    /// @since 0.1.0
    public SystemInfo withGroupTypeFrom(@Nullable ClassLoader loader) {
        var group = this.group;
        checkState(group != null, "A standalone system has no group: %s", this);
        Class<?> type;
        try {
            type = Class.forName(group, false, loader);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "The group " + group + " of " + this + " cannot be loaded: recompile " + host(), e);
        }
        checkState(
                type.isAnnotation(), "The group %s of %s is not an annotation type: recompile %s", group, this, host());
        return withGroupType(type.asSubclass(Annotation.class));
    }

    /// Returns the class literal of the system's group, which a group filter is given.
    ///
    /// @return the group annotation (for a system in a phase, the group the phase names); `null` for a standalone
    /// system, and until [#withGroupType(Class)] sets it
    /// @since 0.1.0
    public @Nullable Class<? extends Annotation> groupType() {
        return placement.groupType();
    }

    @Override
    public String toString() {
        return host() + "#" + method();
    }

    private record AspectNames(
            List<String> all, List<String> none, List<String> any, List<String> changed, List<String> added) {}

    private record Placement(
            @Nullable String phase,
            float interval,
            List<OrderingConstraint> constraints,
            SystemAccess access,
            @Nullable Class<? extends Annotation> groupType) {}
}

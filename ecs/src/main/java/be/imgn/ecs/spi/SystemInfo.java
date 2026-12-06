package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.List;

/// The metadata of a system, reported to the engine by its generated class. Immutable.
///
/// @since 0.1.0
public final class SystemInfo extends MemberInfo {

    private final String group;
    private final boolean flush;
    private final List<String> components;
    private final List<String> all;
    private final List<String> none;
    private final List<String> any;

    /// Creates a system's metadata.
    ///
    /// @param host the host class's binary name
    /// @param method the system method's name
    /// @param declarationIndex the method's index among the host's members, in declaration order
    /// @param group the binary name of the system's group annotation
    /// @param components the binary names of the component parameters' types, in parameter order
    /// @throws NullPointerException if an argument, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative
    /// @since 0.1.0
    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        this(host, method, declarationIndex, group, false, components);
    }

    /// Creates the metadata of a system that may be annotated `@Flush`, whose aspect is its component parameters
    /// until [#withAspect(String[], String[], String[])] sets another.
    ///
    /// @param host the host class's binary name
    /// @param method the system method's name
    /// @param declarationIndex the method's index among the host's members, in declaration order
    /// @param group the binary name of the system's group annotation
    /// @param flush whether the method is annotated `@Flush`
    /// @param components the binary names of the component parameters' types, in parameter order
    /// @throws NullPointerException if an argument, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative
    /// @since 0.1.0
    public SystemInfo(
            String host, String method, int declarationIndex, String group, boolean flush, String... components) {
        super(host, method, declarationIndex);
        this.group = requireNonNull(group, "group");
        this.flush = flush;
        this.components = List.of(components);
        all = this.components;
        none = List.of();
        any = List.of();
    }

    private SystemInfo(SystemInfo info, List<String> all, List<String> none, List<String> any) {
        super(info.host(), info.method(), info.declarationIndex());
        group = info.group;
        flush = info.flush;
        components = info.components;
        this.all = all;
        this.none = none;
        this.any = any;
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
        return new SystemInfo(this, List.of(all), List.of(none), List.of(any));
    }

    /// Returns the binary name of the system's group annotation.
    ///
    /// @return the group annotation's binary name
    /// @since 0.1.0
    public String group() {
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
        return all;
    }

    /// Returns the binary names of the components the system excludes.
    ///
    /// @return the excluded components' binary names; unmodifiable
    /// @since 0.1.0
    public List<String> none() {
        return none;
    }

    /// Returns the binary names of the alternatives, of which an entity needs one when there are any.
    ///
    /// @return the alternatives' binary names; unmodifiable
    /// @since 0.1.0
    public List<String> any() {
        return any;
    }
}

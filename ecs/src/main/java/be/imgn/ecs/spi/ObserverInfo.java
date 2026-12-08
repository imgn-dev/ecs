package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The metadata of an observer, reported to the engine by its generated contribution. Immutable.
///
/// The constructor takes what every observer has; the aspect, the change filters and the captured components are
/// set through copies, [#withAspect(String\[\], String\[\], String\[\])], [#withChanges(String\[\], String\[\])] and
/// [#withCaptured(String\[\])], each only when it differs from the default.
///
/// @since 0.1.0
public final class ObserverInfo extends MemberInfo {

    private final ObserverEvent event;
    private final @Nullable String observed;
    private final List<String> components;
    private final AspectNames aspect;
    private final List<String> captured;

    /// Creates an observer's metadata, whose aspect is the observed component and the component parameters until
    /// [#withAspect(String\[\], String\[\], String\[\])] sets another.
    ///
    /// @param host the host class's binary name
    /// @param method the observer method's name
    /// @param declarationIndex the method's index among the host's members, systems and observers alike, in
    /// declaration order
    /// @param event the event the observer reacts to
    /// @param observed the binary name of the observed component for [ObserverEvent#ADD] and
    /// [ObserverEvent#REMOVE], `null` for [ObserverEvent#CREATE] and [ObserverEvent#DESTROY]
    /// @param components the binary names of the component parameters' types, in parameter order, `@Nullable` ones
    /// included
    /// @throws NullPointerException if an argument other than `observed`, or an element of `components`, is `null`
    /// @throws IllegalArgumentException if `declarationIndex` is negative, if `observed` is `null` for an
    /// addition or a removal, or if it is set for a creation or a destruction
    /// @since 0.1.0
    public ObserverInfo(
            String host,
            String method,
            int declarationIndex,
            ObserverEvent event,
            @Nullable String observed,
            String... components) {
        super(host, method, declarationIndex);
        this.event = requireNonNull(event, "event");
        var componentEvent = event == ObserverEvent.ADD || event == ObserverEvent.REMOVE;
        checkArgument(
                componentEvent == (observed != null),
                "An %s observer %s an observed component: %s#%s",
                event,
                componentEvent ? "needs" : "takes no",
                host,
                method);
        this.observed = observed;
        this.components = List.of(components);
        var all = new ArrayList<String>();
        if (observed != null) {
            all.add(observed);
        }
        for (var component : this.components) {
            if (!all.contains(component)) {
                all.add(component);
            }
        }
        aspect = new AspectNames(List.copyOf(all), List.of(), List.of(), List.of(), List.of());
        captured = List.of();
    }

    private ObserverInfo(ObserverInfo info, AspectNames aspect, List<String> captured) {
        super(info.host(), info.method(), info.declarationIndex());
        event = info.event;
        observed = info.observed;
        components = info.components;
        this.aspect = aspect;
        this.captured = captured;
    }

    /// Returns a copy of this metadata with an aspect, which selects the entities the observer runs for: every
    /// component of `all`, none of `none`, and one of `any` when it is not empty.
    ///
    /// Without it, the aspect is the observed component and every component parameter. With `@Nullable` component
    /// parameters, which are among [#components()] but not required, or aspect annotations, the generated
    /// contribution sets the aspect.
    ///
    /// @param all the binary names of the required components: the observed component, the component parameters'
    /// types except `@Nullable` ones, and the method's required components
    /// @param none the binary names of the excluded components
    /// @param any the binary names of the alternatives, of which an entity needs one; empty if there are none
    /// @return a copy with that aspect
    /// @throws NullPointerException if an array, or one of its elements, is `null`
    /// @since 0.1.0
    public ObserverInfo withAspect(String[] all, String[] none, String[] any) {
        return new ObserverInfo(
                this,
                new AspectNames(List.of(all), List.of(none), List.of(any), aspect.changed(), aspect.added()),
                captured);
    }

    /// Returns a copy of this metadata with change filters: the method's `@Changed` and `@Added` lists, whose
    /// components are already in the aspect's required set.
    ///
    /// @param changed the binary names of the `@Changed` components, of which one must have changed; empty if none
    /// @param added the binary names of the `@Added` components, of which one must have been added; empty if none
    /// @return a copy with those filters
    /// @throws NullPointerException if an array, or one of its elements, is `null`
    /// @since 0.1.0
    public ObserverInfo withChanges(String[] changed, String[] added) {
        return new ObserverInfo(
                this,
                new AspectNames(aspect.all(), aspect.none(), aspect.any(), List.of(changed), List.of(added)),
                captured);
    }

    /// Returns a copy of this metadata with the components a removal observer reads: the engine copies them, with
    /// their stamps, before the entity loses them.
    ///
    /// @param captured the binary names of every component parameter and every component of the change filters
    /// @return a copy capturing them
    /// @throws NullPointerException if `captured`, or one of its elements, is `null`
    /// @throws IllegalStateException if the observer observes an addition or a creation, which read current values
    /// @since 0.1.0
    public ObserverInfo withCaptured(String[] captured) {
        checkState(
                event == ObserverEvent.REMOVE || event == ObserverEvent.DESTROY,
                "Only a removal observer captures components: %s",
                this);
        return new ObserverInfo(this, aspect, List.of(captured));
    }

    /// Returns the event the observer reacts to.
    ///
    /// @return the event
    /// @since 0.1.0
    public ObserverEvent event() {
        return event;
    }

    /// Returns the observed component of an addition or a removal observer.
    ///
    /// @return its binary name, or `null` for a creation or a destruction observer
    /// @since 0.1.0
    public @Nullable String observed() {
        return observed;
    }

    /// Returns the component parameters' types.
    ///
    /// @return their binary names, in parameter order, `@Nullable` ones included
    /// @since 0.1.0
    public List<String> components() {
        return components;
    }

    /// Returns the required components of the observer's aspect.
    ///
    /// @return their binary names
    /// @since 0.1.0
    public List<String> all() {
        return aspect.all();
    }

    /// Returns the excluded components of the observer's aspect.
    ///
    /// @return their binary names
    /// @since 0.1.0
    public List<String> none() {
        return aspect.none();
    }

    /// Returns the alternatives of the observer's aspect, of which an entity needs one.
    ///
    /// @return their binary names; empty if there are none
    /// @since 0.1.0
    public List<String> any() {
        return aspect.any();
    }

    /// Returns the components of the observer's `@Changed` filter.
    ///
    /// @return their binary names; empty if there are none
    /// @since 0.1.0
    public List<String> changed() {
        return aspect.changed();
    }

    /// Returns the components of the observer's `@Added` filter.
    ///
    /// @return their binary names; empty if there are none
    /// @since 0.1.0
    public List<String> added() {
        return aspect.added();
    }

    /// Returns the components a removal observer reads, which the engine captures before the entity loses them.
    ///
    /// @return their binary names; empty for an addition or a creation observer
    /// @since 0.1.0
    public List<String> captured() {
        return captured;
    }

    @Override
    public String toString() {
        return host() + "#" + method();
    }

    private record AspectNames(
            List<String> all, List<String> none, List<String> any, List<String> changed, List<String> added) {}
}

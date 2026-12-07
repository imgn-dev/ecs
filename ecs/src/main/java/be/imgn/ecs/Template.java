package be.imgn.ecs;

import be.imgn.ecs.internal.ApiAccess;
import be.imgn.ecs.internal.TemplateState;

/// An immutable set of component values that spawns entities: [World#spawn(Template)] between ticks,
/// [Commands#spawn(Template)] during a tick.
///
/// A template is built once, at setup, by a [Builder] from [World#template()], and spawned many times. It stores its
/// values in a private one-row table of its target archetype, and caches that archetype's table when it is built, so
/// a spawn creates the entity straight in its table with one cell copy per column: no transition lookup, no
/// allocation, no per-type code. The values are copied in shallowly when the builder takes them; a reference member
/// shares its object with every spawned entity.
///
/// Building may create and match a table, so it happens between ticks: in a host's `@Inject` constructor before
/// engine build, or in code between ticks. [World#template()], [#derive()] and [Builder#build()] throw
/// [IllegalStateException] during a tick and from an observer, and `build()` also while a cursor opened between
/// ticks is open.
///
/// Per-spawn values follow the recipe pattern: spawn, then add the varying components to the new entity, which
/// overwrites them in place. In a buffer, a spawn and the adds and removes that follow it on its provisional handle
/// are applied together, so the overwrite costs no row move:
///
/// ```java
/// long entity = commands.spawn(goblin);
/// position.x(x);
/// position.y(y);
/// positions.add(commands, entity, position);   // already has a Position: overwritten in place
/// ```
///
/// A relationship in a template has a target fixed when the template is built; a relationship whose target varies
/// per spawn stays out of the template and is added per spawn. A target that died after `build()` is checked at each
/// spawn: [World#spawn(Template)] throws, and a buffered spawn applies the relationship's [OnTargetDestroyed]
/// policy.
///
/// @since 0.1.0
public final class Template {

    static {
        ApiAccess.templates(new Access());
    }

    private final TemplateState state;

    private Template(TemplateState state) {
        this.state = state;
    }

    /// Returns a builder holding a copy of this template's values, to build a new, independent template from: its
    /// `with` and `tag` add or replace components, and this template is unchanged. Removing a component is not
    /// provided: build another template. The copied relationships keep their targets, checked again by
    /// [Builder#build()].
    ///
    /// @return a new builder
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    /// @since 0.1.0
    public Builder derive() {
        return state.derive();
    }

    /// The builder of a template, from [World#template()] or [Template#derive()]; implemented by the engine only.
    ///
    /// Adding a component twice keeps the last value. Each [#build()] makes an independent template, and the
    /// builder stays usable.
    ///
    /// @since 0.1.0
    public interface Builder {

        /// Adds a component, copying the value's stored members in, or replaces the value of a component
        /// already added; a tag instance adds the tag.
        ///
        /// The component is resolved from the value's class as [World#add(long, Object)] resolves it, and the
        /// copy is shallow. The entity references of the value are checked once copied: a provisional handle
        /// from [Commands#create()] can never be remapped in a template, and a relationship's target must be
        /// alive. A plain [EntityRef] member may hold `0L` or a dead handle. If the value is refused, or
        /// reading it throws, the builder is left as it was.
        ///
        /// @param component the value
        /// @return this builder
        /// @throws NullPointerException if `component` is `null`
        /// @throws IllegalArgumentException if the value's class is not a component or is several components
        /// at once, if an entity reference of the value is a provisional handle, or if the value is a
        /// relationship whose target is not alive (`0L` included)
        /// @since 0.1.0
        Builder with(Object component);

        /// Adds a tag.
        ///
        /// A data component, a relationship included, is added with a value instead: `with(value)`, or
        /// `with(world.newValue(C.class))` for its defaults.
        ///
        /// @param tag the tag's component type
        /// @return this builder
        /// @throws NullPointerException if `tag` is `null`
        /// @throws IllegalArgumentException if `tag` is not a component type itself, or is a data component
        /// @since 0.1.0
        Builder tag(Class<?> tag);

        /// Builds an immutable template of the values added so far, resolving and caching its target table,
        /// created and matched now if the world has none yet. An empty template is legal: spawning it creates
        /// an entity without components. Every relationship target must still be alive, as `with` requires:
        /// a builder from [Template#derive()] or kept since its `with` may hold a target destroyed since.
        ///
        /// @return a new template
        /// @throws IllegalStateException if an observer is running, if a tick is running, or if a cursor opened
        /// between ticks is open
        /// @throws IllegalArgumentException if a relationship's target is no longer alive
        /// @since 0.1.0
        Template build();
    }

    // The engine's bridge to the constructor and the state, which are not part of the API.
    private static final class Access implements ApiAccess.TemplateAccess {
        @Override
        public Template newTemplate(TemplateState state) {
            return new Template(state);
        }

        @Override
        public TemplateState state(Template template) {
            return template.state;
        }
    }
}

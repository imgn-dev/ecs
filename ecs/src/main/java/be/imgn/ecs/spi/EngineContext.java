package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;

/// What the engine hands to [SystemContribution#create(EngineContext)] for building systems.
///
/// @since 0.1.0
public interface EngineContext {

    /// Returns a component's id in this engine.
    ///
    /// @param binaryName the component type's binary name
    /// @return the component's id, or `-1` if the world has no descriptor for it (engine build then fails, naming
    /// the component and the system)
    /// @since 0.1.0
    int componentId(String binaryName);

    /// Returns the engine's world, for the systems' `World` parameters.
    ///
    /// @return the world
    /// @since 0.1.0
    World world();

    /// Returns the world's store support, for the systems' `Store` parameters.
    ///
    /// @return the store support
    /// @since 0.1.0
    StoreSupport stores();

    /// Returns the id of the component of a member's `Store` parameter, for the store's constructor.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @param binaryName the component type's binary name
    /// @return the component's id
    /// @throws NullPointerException if an argument is `null`
    /// @throws IllegalStateException if the world has no descriptor for the component (naming the component and the
    /// member)
    /// @since 0.1.0
    int storeComponentId(MemberInfo member, String binaryName);

    /// Returns a member's buffer, for its `Commands` parameter and as the owner of its `Store` parameters.
    ///
    /// The first call for a member creates its buffer; later calls return the same one. A system's buffer is
    /// applied at the end of its group's tick, in the group's system order, or earlier by a `@Flush` system.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @return the member's buffer
    /// @throws NullPointerException if `member` is `null`
    /// @throws IllegalStateException if the engine is already built
    /// @since 0.1.0
    Commands commands(MemberInfo member);

    /// Builds the query of a member's `Query` parameter, matched against every table of the world from now on.
    ///
    /// The query is usable only while [Queries#begin(Query)] and [Queries#end(Query)] bracket its system's run.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @param all the binary names of the required components
    /// @param none the binary names of the excluded components
    /// @param any the binary names of the alternatives, of which an entity needs one; empty if there are none
    /// @return the query
    /// @throws NullPointerException if an argument, or an element of an array, is `null`
    /// @throws IllegalStateException if the engine is already built, or if the world has no descriptor for a
    /// component (naming the component and the member)
    /// @throws IllegalArgumentException if the aspect has no requirement (`all` and `any` empty), or can
    /// never match
    /// @since 0.1.0
    Query query(MemberInfo member, String[] all, String[] none, String[] any);

    /// Builds the query of a member's `Query` parameter with change filters, its `@Changed` and `@Added` lists:
    /// the engine tracks their components. The query is usable only while
    /// [Queries#begin(Query, int, int)] and [Queries#end(Query)] bracket its system's run, and holds the entities
    /// that passed both filters in the window `begin` gives.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @param all the binary names of the required components, the filters' components included
    /// @param none the binary names of the excluded components
    /// @param any the binary names of the alternatives, of which an entity needs one; empty if there are none
    /// @param changed the binary names of the `@Changed` components, of which one must have changed; empty if none
    /// @param added the binary names of the `@Added` components, of which one must have been added; empty if none
    /// @return the query
    /// @throws NullPointerException if an argument, or an element of an array, is `null`
    /// @throws IllegalStateException if the engine is already built, or if the world has no descriptor for a
    /// component (naming the component and the member)
    /// @throws IllegalArgumentException if the aspect has no requirement, or can never match
    /// @since 0.1.0
    Query query(MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added);

    /// Returns the descriptor of a provided value, whose generated subclass owns the value's slot.
    ///
    /// @param binaryName the value annotation's binary name
    /// @return the value's descriptor
    /// @throws NullPointerException if `binaryName` is `null`
    /// @throws IllegalStateException if the engine is already built
    /// @throws IllegalArgumentException if no descriptor names the value (never reached by generated code: engine
    /// build checks every value use before it calls any contribution)
    /// @since 0.1.0
    ValueDescriptor value(String binaryName);

    /// Tells whether engine build decided to build a member: its contribution creates the member only then, so a
    /// member a filter excludes is never instantiated, and looks up nothing.
    ///
    /// @param member one of the very instances its contribution's [SystemContribution#members()] returned
    /// @return `true` if the member is built
    /// @throws NullPointerException if `member` is `null`
    /// @throws IllegalArgumentException if no contribution listed that instance in its members
    /// @since 0.1.0
    boolean builds(MemberInfo member);
}

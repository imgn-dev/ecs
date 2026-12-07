package be.imgn.ecs.spi;

import java.util.List;
import org.jspecify.annotations.Nullable;

/// The systems and observers of one host class, generated as `$Host$$Systems` and contributed to
/// `Set<SystemContribution>`.
///
/// @since 0.1.0
public abstract class SystemContribution {

    /// Creates a contribution.
    ///
    /// @since 0.1.0
    protected SystemContribution() {}

    /// Creates the host's systems, in declaration order, sharing one host instance: those of [#members()] for
    /// which [EngineContext#builds(MemberInfo)] answers `true`, each given its very instance.
    ///
    /// The engine calls it once, when it is built.
    ///
    /// @param context the engine's component ids and world
    /// @return the host's systems
    /// @since 0.1.0
    public abstract GeneratedSystem[] create(EngineContext context);

    /// Returns the provided values its systems provide and consume, with the kind and type they were compiled against.
    ///
    /// The engine calls it before any [#create(EngineContext)], when it checks every value use against the value
    /// descriptors present: the list is made of constants, so reading it loads no generated system class.
    ///
    /// @return one use per provision and per consumed parameter, in declaration order; empty by default
    /// @since 0.1.0
    public List<ValueUse> values() {
        return List.of();
    }

    /// Creates the host's observers, in declaration order, sharing the host instance of its systems.
    ///
    /// The engine calls it once, when it is built, right after [#create(EngineContext)]. A host with observers only
    /// has a contribution whose `create` returns no system.
    ///
    /// @param context the engine's component ids and world
    /// @return the host's observers; none by default
    /// @since 0.1.0
    public GeneratedObserver[] observers(EngineContext context) {
        return new GeneratedObserver[0];
    }
    /// Returns the host class.
    ///
    /// The engine reads it before any [#create(EngineContext)], for its host filter and for the messages that name
    /// where the host's code comes from. Contributions generated before engine composition existed return `null`:
    /// the engine then sees their members only once created, applies no filter to them and checks no layout.
    ///
    /// @return the host class, or `null` for a contribution generated before engine composition existed
    /// @since 0.1.0
    public @Nullable Class<?> hostType() {
        return null;
    }

    /// Returns the metadata of every member: each system's [SystemInfo] and each observer's [ObserverInfo].
    ///
    /// The engine reads it before any [#create(EngineContext)] and decides which members it builds; `create` and
    /// [#observers(EngineContext)] create only those for which [EngineContext#builds(MemberInfo)] answers `true`,
    /// passing them these very instances.
    ///
    /// @return the systems and observers, interleaved in declaration order; empty by default
    /// @since 0.1.0
    public List<MemberInfo> members() {
        return List.of();
    }

    /// Returns the components its members were compiled against, with their layout hashes.
    ///
    /// The engine reads it before any [#create(EngineContext)] and checks each built member's uses against the
    /// components on the path: the list is made of constants, so reading it loads no generated class.
    ///
    /// @return one use per (member, component), in member then first-use order; empty by default
    /// @since 0.1.0
    public List<LayoutUse> layouts() {
        return List.of();
    }
}

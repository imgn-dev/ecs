package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import java.util.List;

/// A system's access, from its signature and its `@Reads`, `@Writes` and `@Parallel` annotations: what the engine
/// needs to tell which systems of a parallel group may run at the same time, and how. Immutable.
///
/// Keys are binary names: components, and the resource classes of `@Reads` and `@Writes`. The engine adds the access
/// of provided values itself: a provider writes its value annotation's key, a consumer reads it.
///
/// @param reads the keys the system reads and does not write
/// @param writes the keys the system writes, which it may read too
/// @param declared whether the method carries `@Reads` or `@Writes`, even with an empty array: a no-entity system that
/// declares its access is no longer exclusive
/// @param groupParallel the `parallel` element of the system's group annotation, `true` for a standalone system
/// @param parallel whether the method carries `@Parallel`: its rows are split into chunks across the workers
/// @since 0.1.0
public record SystemAccess(
        List<String> reads, List<String> writes, boolean declared, boolean groupParallel, boolean parallel) {

    /// The access of a system whose metadata sets none: no keys, not declared, in a parallel group, not `@Parallel`.
    ///
    /// @since 0.1.0
    public static final SystemAccess DEFAULT = new SystemAccess(List.of(), List.of(), false, true, false);

    /// Creates a system's access, copying the lists.
    ///
    /// @param reads the keys the system reads and does not write
    /// @param writes the keys the system writes
    /// @param declared whether the method carries `@Reads` or `@Writes`
    /// @param groupParallel the `parallel` element of the system's group annotation
    /// @param parallel whether the method carries `@Parallel`
    /// @throws NullPointerException if a list, or one of its elements, is `null`
    /// @since 0.1.0
    public SystemAccess {
        reads = List.copyOf(requireNonNull(reads, "reads"));
        writes = List.copyOf(requireNonNull(writes, "writes"));
    }
}

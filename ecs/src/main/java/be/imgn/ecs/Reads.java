package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares keys a system reads beyond its signature: state the engine cannot see, which a parallel group must know
/// to keep systems that write it from running at the same time.
///
/// ```java
/// @Update
/// @After(Scoring.class)
/// @Reads(ScoreBoard.class)          // no longer exclusive; never overlaps a system that writes ScoreBoard
/// void publish() { board.publishTotal(); }
/// ```
///
/// A key is any class: a component, or a resource class standing for some state, such as an injected service. Two
/// systems conflict when one writes a key the other reads or writes, and conflicting systems of a parallel group
/// never run at the same time; their order stays the defined order. A system's signature already declares its
/// components: a component parameter, a `Store<C>` or a `RelationStore<C>` reads its component when `@Read`, writes
/// it otherwise; the components of its aspect and of its `Query` parameters are read.
///
/// A no-entity system is exclusive, conflicting with every system of its group, until it declares its access:
/// `@Reads({})` alone lifts that. Systems of one host always conflict.
///
/// **The parallel contract.** With workers ([EngineConfig#workers(java.util.concurrent.ThreadFactory)]), state the
/// engine cannot see must be declared: a system that touches state of another system without declaring a key both
/// share runs concurrently with it, a data race with undefined results that no check catches. The same holds for a
/// store or a `Commands` kept in a host field and used by another system.
///
/// Keys must be classes or interfaces; a primitive, an array, `void`, or a key also in [Writes] is a compile error,
/// as is the annotation on an observer or on a method that is not a system. On a [Standalone] system it has no effect
/// (a compile note).
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Reads {

    /// Returns the keys the system reads.
    ///
    /// @return the keys, possibly none
    /// @since 0.1.0
    Class<?>[] value();
}

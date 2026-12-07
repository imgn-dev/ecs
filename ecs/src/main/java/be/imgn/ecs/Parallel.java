package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Splits a per-entity system's rows across the workers: each tick, the rows of its matching tables are cut into
/// chunks that never cross a table, and every participant (the workers and the loop thread) runs chunks with an
/// instance of the system of its own.
///
/// ```java
/// @Update
/// @Parallel
/// void bleed(Health health, @EntityId long entity, Commands commands) {
///     health.points--;
///     if (health.points <= 0) {
///         commands.destroy(entity);   // applied at the flush, in chunk order: the same result as sequentially
///     }
/// }
/// ```
///
/// Each chunk records into a buffer of its own, and the flush applies them in chunk order, the sequential row order,
/// so the results and the real handles do not depend on which thread ran which chunk. The method must be safe to call
/// from several threads at once on its host: it must not write host state that another chunk reads or writes. A
/// provisional handle passed through shared state from a later chunk to an earlier one fails the flush.
///
/// It works in any group, parallel or not, and in a system's own tick; without workers the system runs sequentially
/// on the loop thread, in row order. It combines with [Flush] (the flush follows the last chunk) and [Interval] (one
/// accumulator check per tick).
///
/// Only per-entity systems take it: on a no-entity system, a provider of a value, an observer or a method that is not
/// a system it is a compile error, as is a writable `Store<C>` or `RelationStore<C>` parameter, or a `@Read` one of a
/// component the system writes.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Parallel {}

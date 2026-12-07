package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Declares keys a system writes beyond its signature, reading them too: state the engine cannot see, which a
/// parallel group must know to keep systems that read or write it from running at the same time.
///
/// ```java
/// @Update
/// @Writes(ScoreBoard.class)
/// void score(@Read Health health, @EntityId long entity) { board.recordAlive(entity); }
/// ```
///
/// The rules and the parallel contract are those of [Reads]. A key also in `Reads` is a compile error.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Writes {

    /// Returns the keys the system writes.
    ///
    /// @return the keys, possibly none
    /// @since 0.1.0
    Class<?>[] value();
}

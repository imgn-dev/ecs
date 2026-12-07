package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Runs a system at most once per tick, once enough time has accumulated: each tick adds its delta to an
/// accumulator, clamped to twice the interval; when the accumulator reaches the interval, the system runs with the
/// interval as its [Delta] and the interval is taken off the accumulator.
///
/// ```java
/// @Update
/// @Interval(0.5f)
/// void autosave(@Delta float delta) { ... }   // delta is 0.5f whenever it runs
/// ```
///
/// With ticks of 0.3, a 0.5 interval runs at 0.6, 1.2, 1.5, 2.1 and so on. A long tick runs it once, not once per
/// interval it covers, and the clamp keeps it from running on every following tick to catch up.
///
/// Per-entity and no-entity systems take it; on a method that is not a system it is a compile error.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(METHOD)
public @interface Interval {

    /// Returns the interval, in units of the tick delta.
    ///
    /// @return the interval; positive and finite, else a compile error
    /// @since 0.1.0
    float value();
}

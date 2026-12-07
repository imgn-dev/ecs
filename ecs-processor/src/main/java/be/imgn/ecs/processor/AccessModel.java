package be.imgn.ecs.processor;

import java.util.List;
import javax.lang.model.element.TypeElement;

/// What a system reads and writes, for the engine's conflict rules, and whether it runs on worker threads.
///
/// @param reads the keys it only reads: its `@Read` components, the components its aspect and its queries require
/// that it does not take, its `@Read` stores' components and its `@Reads` keys, none of them written
/// @param writes the keys it writes: its other components, its writable stores' components and its `@Writes` keys
/// @param declared whether the method carries `@Reads` or `@Writes`
/// @param groupParallel the `parallel` element of its group annotation, `true` for a standalone system
/// @param parallel whether the method is `@Parallel`, its rows split into chunks over the workers
record AccessModel(
        List<TypeElement> reads, List<TypeElement> writes, boolean declared, boolean groupParallel, boolean parallel) {}

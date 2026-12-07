/// `ParallelScalingBenchmark` and `FalseSharingBenchmark` (milestone 11): the library on its workers against
/// hand-written parallel loops of the same shape on as many threads, synchronized by a spin-then-park barrier and
/// padded as the engine pads its systems.
@NullMarked
package be.imgn.ecs.benchmarks.parallel;

import org.jspecify.annotations.NullMarked;

package be.imgn.ecs.benchmarks.values;

/// The camera of `ObjectValueBenchmark`: what `Culling` reads.
///
/// @param x the abscissa of the view's centre
/// @param range the half-width of the view
record Camera(float x, float range) {}

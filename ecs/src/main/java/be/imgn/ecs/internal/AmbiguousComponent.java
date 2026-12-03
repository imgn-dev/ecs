package be.imgn.ecs.internal;

import java.util.List;

/// The resolution of a class that is a subtype of several components at once, which a value cannot be.
///
/// @param components the binary names of those components, sorted
record AmbiguousComponent(List<String> components) implements ClassResolution {}

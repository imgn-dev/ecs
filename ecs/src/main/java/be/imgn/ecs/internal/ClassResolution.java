package be.imgn.ecs.internal;

/// What a runtime class resolves to: its component, no component, or several at once.
sealed interface ClassResolution permits ComponentType, NotAComponent, AmbiguousComponent {}

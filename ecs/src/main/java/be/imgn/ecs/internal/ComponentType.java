package be.imgn.ecs.internal;

import be.imgn.ecs.spi.ComponentDescriptor;

/// A component registered in a world.
///
/// @param id the component's id
/// @param descriptor its descriptor
/// @param defaultInstance a detached value holding its defaults, created once when the world is built; never handed out
record ComponentType(int id, ComponentDescriptor descriptor, Object defaultInstance) implements ClassResolution {}

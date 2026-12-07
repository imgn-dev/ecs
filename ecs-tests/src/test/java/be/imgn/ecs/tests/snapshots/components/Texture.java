package be.imgn.ecs.tests.snapshots.components;

/// A resource a snapshot cannot hold, resolved again after a load.
///
/// @param key the atlas key it was resolved from
public record Texture(String key) {}

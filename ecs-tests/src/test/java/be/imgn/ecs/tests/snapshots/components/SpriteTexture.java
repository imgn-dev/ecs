package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import org.jspecify.annotations.Nullable;

/// The milestone's sprite: its atlas key is serialized, its texture is not.
@Component
public class SpriteTexture {
    /// The atlas key.
    public @Nullable String atlasKey;
    /// Not serialized: `null` after a load, resolved again by `Textures`.
    public transient @Nullable Texture texture;
}

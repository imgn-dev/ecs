package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.tests.snapshots.components.Texture;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Resolves textures by atlas key.
@Singleton
public final class TextureCache {

    /// Creates the cache.
    @Inject
    public TextureCache() {}

    /// Returns the texture of an atlas key.
    ///
    /// @param key the atlas key
    /// @return its texture
    public Texture get(String key) {
        return new Texture(key);
    }
}

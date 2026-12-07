package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.Added;
import be.imgn.ecs.tests.snapshots.components.SpriteTexture;
import be.imgn.inject.Inject;

/// The milestone's `Textures`: loaded rows are stamped added, so it resolves every loaded sprite's texture on its
/// next run.
public final class Textures {

    private final TextureCache cache;

    /// Creates the host.
    ///
    /// @param cache the cache
    @Inject
    public Textures(TextureCache cache) {
        this.cache = cache;
    }

    @Snapshotting
    @Added(SpriteTexture.class)
    void resolve(SpriteTexture sprite) {
        var key = sprite.atlasKey;
        if (key != null) {
            sprite.texture = cache.get(key);
        }
    }
}

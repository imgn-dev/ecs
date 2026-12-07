package be.imgn.ecs.docs.examples.serialization;

import be.imgn.ecs.Added;
import be.imgn.inject.Inject;

public class Textures {
    private final TextureCache cache;

    @Inject
    public Textures(TextureCache cache) {
        this.cache = cache;
    }

    @Frame
    @Added(Sprite.class)
    void load(Sprite sprite) {
        sprite.texture = cache.get(sprite.name);
    }
}

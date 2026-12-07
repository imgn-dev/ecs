package be.imgn.ecs.docs.examples.serialization;

import be.imgn.inject.Singleton;
import java.util.HashMap;
import java.util.Map;

@Singleton
public class TextureCache {
    private final Map<String, Texture> textures = new HashMap<>();

    Texture get(String name) {
        return textures.computeIfAbsent(name, Texture::new);
    }
}

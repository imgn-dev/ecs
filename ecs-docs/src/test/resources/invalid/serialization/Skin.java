package be.imgn.ecs.docs.examples.serialization;

import be.imgn.ecs.Component;

@Component
public interface Skin {
    Texture texture();

    void texture(Texture texture);
}

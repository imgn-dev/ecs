package be.imgn.ecs.docs.examples.serialization;

import be.imgn.ecs.Component;
import org.jspecify.annotations.Nullable;

@Component
public class Sprite {
    public String name = "";
    public transient @Nullable Texture texture;
}

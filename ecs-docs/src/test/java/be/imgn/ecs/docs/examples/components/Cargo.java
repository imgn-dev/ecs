package be.imgn.ecs.docs.examples.components;

import be.imgn.ecs.Component;
import java.util.List;

@Component
public class Cargo {
    public int mass;
    public transient List<String> manifest = List.of();
}

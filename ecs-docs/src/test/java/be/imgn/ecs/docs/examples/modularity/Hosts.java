package be.imgn.ecs.docs.examples.modularity;

import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class Hosts {
    private final List<String> created = new ArrayList<>();

    void created(String host) {
        created.add(host);
    }

    List<String> created() {
        return List.copyOf(created);
    }
}

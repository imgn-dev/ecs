package be.imgn.ecs.docs.examples.scheduling;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class Journal {
    private final List<String> entries = new ArrayList<>();

    @Inject
    public Journal() {}

    void add(String entry) {
        entries.add(entry);
    }

    List<String> entries() {
        return List.copyOf(entries);
    }
}

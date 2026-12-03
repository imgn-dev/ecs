package be.imgn.ecs.tests;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// The systems that ran, in order.
@Singleton
public final class Journal {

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

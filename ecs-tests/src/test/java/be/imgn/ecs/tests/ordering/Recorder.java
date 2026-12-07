package be.imgn.ecs.tests.ordering;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// The systems that ran, in order, as `Host.method`; public, so separately compiled fixtures record here too.
@Singleton
public final class Recorder {

    private final List<String> entries = new ArrayList<>();

    /// Creates an empty recorder.
    @Inject
    public Recorder() {}

    /// Records that a system ran.
    ///
    /// @param entry the system, as `Host.method`
    public void add(String entry) {
        entries.add(entry);
    }

    /// Returns the systems that ran since the last clear, in order.
    ///
    /// @return the entries
    public List<String> entries() {
        return List.copyOf(entries);
    }

    /// Forgets every entry.
    public void clear() {
        entries.clear();
    }
}

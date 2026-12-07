package be.imgn.ecs.tests.activation;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// The systems that ran, in order, as `Host.method`. Clearing keeps the backing array, so a cleared log records
/// without allocating once it has grown.
@Singleton
public final class Log {

    private final List<String> entries = new ArrayList<>();

    /// Creates an empty log.
    @Inject
    public Log() {}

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

    /// Returns how many systems ran since the last clear.
    ///
    /// @return the count
    public int size() {
        return entries.size();
    }

    /// Forgets every entry.
    public void clear() {
        entries.clear();
    }
}

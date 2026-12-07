package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.World;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/// What the snapshot tests' hosts recorded, the switch of the throwing observer, and the scripts the scripted members
/// run: one per injector.
@Singleton
public final class Archive {

    private final List<String> entries = new ArrayList<>();
    private boolean failing;
    private @Nullable Consumer<World> script;

    /// Creates an empty archive.
    @Inject
    public Archive() {}

    /// Records an entry.
    ///
    /// @param entry the entry
    public void add(String entry) {
        entries.add(entry);
    }

    /// Returns every entry since the last clear, in order.
    ///
    /// @return the entries
    public List<String> entries() {
        return List.copyOf(entries);
    }

    /// Returns the entries that start with a prefix, in order.
    ///
    /// @param prefix the prefix
    /// @return the entries
    public List<String> entries(String prefix) {
        return entries.stream().filter(entry -> entry.startsWith(prefix)).toList();
    }

    /// Forgets every entry.
    public void clear() {
        entries.clear();
    }

    /// Makes the gauge add observer throw, or not.
    ///
    /// @param fail whether it throws
    public void failing(boolean fail) {
        failing = fail;
    }

    /// Sets the script the scripted system and observer run, or none.
    ///
    /// @param run the script
    public void script(@Nullable Consumer<World> run) {
        script = run;
    }

    boolean isFailing() {
        return failing;
    }

    void run(World world) {
        var run = script;
        if (run != null) {
            run.accept(world);
        }
    }
}

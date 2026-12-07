package be.imgn.ecs.tests.templates;

import be.imgn.ecs.World;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/// What the template tests' hosts recorded, and the scripts their scripted members run: one per injector.
@Singleton
public final class Logbook {

    private final List<String> entries = new ArrayList<>();
    private @Nullable Consumer<Act> act;
    private @Nullable Consumer<Act> follow;
    private @Nullable Consumer<World> turret;

    /// Creates an empty logbook.
    @Inject
    public Logbook() {}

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

    /// Sets the script the yard's first system runs each tick, or none.
    ///
    /// @param script the script
    public void act(@Nullable Consumer<Act> script) {
        act = script;
    }

    /// Sets the script the yard's second system runs each tick, or none.
    ///
    /// @param script the script
    public void follow(@Nullable Consumer<Act> script) {
        follow = script;
    }

    /// Sets the script the turret add observer runs, or none.
    ///
    /// @param script the script
    public void turret(@Nullable Consumer<World> script) {
        turret = script;
    }

    void runAct(Act call) {
        var script = act;
        if (script != null) {
            script.accept(call);
        }
    }

    void runFollow(Act call) {
        var script = follow;
        if (script != null) {
            script.accept(call);
        }
    }

    void runTurret(World world) {
        var script = turret;
        if (script != null) {
            script.accept(world);
        }
    }
}

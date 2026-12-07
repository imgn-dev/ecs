package be.imgn.ecs.tests.relations;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/// What the relationship tests' hosts recorded, the scripts their scripted members run, and what a script keeps for a
/// later one: one per injector.
@Singleton
public final class Kin {

    private final List<String> entries = new ArrayList<>();
    private final Map<String, Consumer<Call>> scripts = new HashMap<>();
    private long kept;
    private @Nullable Call keptCall;

    /// Creates an empty ledger.
    @Inject
    public Kin() {}

    /// Records an entry.
    ///
    /// @param entry the entry
    public void add(String entry) {
        entries.add(entry);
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

    /// Sets the script a scripted member runs, replacing any earlier one.
    ///
    /// @param member the member's method name
    /// @param script the script
    public void script(String member, Consumer<Call> script) {
        scripts.put(member, script);
    }

    /// Removes every script.
    public void unscript() {
        scripts.clear();
    }

    /// Runs the script of a member, if it has one.
    ///
    /// @param member the member's method name
    /// @param call what the member received
    void run(String member, Call call) {
        var script = scripts.get(member);
        if (script != null) {
            script.accept(call);
        }
    }

    /// Returns the handle a script kept.
    ///
    /// @return the handle
    public long kept() {
        return kept;
    }

    /// Keeps a handle for a later script.
    ///
    /// @param kept the handle
    public void keep(long kept) {
        this.kept = kept;
    }

    /// Returns the call a script kept.
    ///
    /// @return the call
    public Call keptCall() {
        if (keptCall == null) {
            throw new IllegalStateException("No call kept");
        }
        return keptCall;
    }

    /// Keeps a call for later, its stores and buffer included.
    ///
    /// @param call the call
    public void keepCall(Call call) {
        keptCall = call;
    }
}

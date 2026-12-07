package be.imgn.ecs.tests.observers;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/// What the observer tests' hosts recorded, and the scripts their scripted members run: one per injector.
@Singleton
public final class Ledger {

    private final List<String> entries = new ArrayList<>();
    private final Map<String, Consumer<Call>> scripts = new HashMap<>();
    private int factor = 1;
    private boolean healing;
    private long failAt;

    /// Creates an empty ledger.
    @Inject
    public Ledger() {}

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

    /// Sets the script a scripted member runs, replacing any earlier one.
    ///
    /// @param member the member's name, as `Host.method`
    /// @param script the script
    public void script(String member, Consumer<Call> script) {
        scripts.put(member, script);
    }

    /// Removes the script of a member.
    ///
    /// @param member the member's name, as `Host.method`
    public void unscript(String member) {
        scripts.remove(member);
    }

    /// Runs the script of a member, if it has one.
    ///
    /// @param member the member's name, as `Host.method`
    /// @param call what the member received
    void run(String member, Call call) {
        var script = scripts.get(member);
        if (script != null) {
            script.accept(call);
        }
    }

    /// Returns the factor the vitality rules scale hostile vitality by.
    ///
    /// @return the factor
    public int factor() {
        return factor;
    }

    /// Sets the factor the vitality rules scale hostile vitality by.
    ///
    /// @param factor the factor
    public void factor(int factor) {
        this.factor = factor;
    }

    /// Returns whether the healing system adds a point to every vitality it sees.
    ///
    /// @return whether it heals
    public boolean healing() {
        return healing;
    }

    /// Sets whether the healing system adds a point to every vitality it sees.
    ///
    /// @param healing whether it heals
    public void healing(boolean healing) {
        this.healing = healing;
    }

    /// Returns the entity at which the failing observers throw, or `0` for none.
    ///
    /// @return the entity
    public long failAt() {
        return failAt;
    }

    /// Sets the entity at which the failing observers throw, or `0` for none.
    ///
    /// @param failAt the entity
    public void failAt(long failAt) {
        this.failAt = failAt;
    }
}

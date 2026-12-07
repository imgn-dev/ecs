package be.imgn.ecs.tests.activation;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.World;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.function.Consumer;

/// Systems running what a test hands them: an action with the system's buffer in the first system of [Relayed] and
/// [Gated] and in a standalone system, and a check in the last system of [Relayed].
@Singleton
public final class Operator {

    private final Log log;
    private Consumer<Commands> action = commands -> {};
    private Runnable check = () -> {};
    private int seen = -1;

    /// Creates the host.
    ///
    /// @param log where its systems record
    @Inject
    public Operator(Log log) {
        this.log = log;
    }

    /// Sets what the systems taking a buffer run.
    ///
    /// @param action the action, given the running system's buffer
    public void action(Consumer<Commands> action) {
        this.action = action;
    }

    /// Sets what the last system of [Relayed] runs.
    ///
    /// @param check the check
    public void check(Runnable check) {
        this.check = check;
    }

    /// Returns the entity count the last system of [Gated] last saw, or -1.
    ///
    /// @return the count
    public int seen() {
        return seen;
    }

    @Relayed
    @Writes(Log.class)
    void order(Commands commands) {
        log.add("Operator.order");
        action.accept(commands);
    }

    @Relayed
    @Writes(Log.class)
    void obey() {
        log.add("Operator.obey");
        check.run();
    }

    @Gated
    @Writes(Log.class)
    void command(Commands commands) {
        log.add("Operator.command");
        action.accept(commands);
    }

    @Gated
    @Flush
    @Writes(Log.class)
    void gate() {
        log.add("Operator.gate");
    }

    @Gated
    @Writes(Log.class)
    void comply(World world) {
        log.add("Operator.comply");
        seen = world.entityCount();
    }

    @Standalone
    void solo(Commands commands) {
        log.add("Operator.solo");
        action.accept(commands);
    }

    @Standalone
    @Interval(0.5f)
    void sometimes() {
        log.add("Operator.sometimes");
    }
}

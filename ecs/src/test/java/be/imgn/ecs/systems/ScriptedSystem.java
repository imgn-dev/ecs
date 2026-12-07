package be.imgn.ecs.systems;

import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import java.util.List;

/// A system whose run records its name in a log, then runs a step that tests set: tick another group, throw...
public final class ScriptedSystem extends GeneratedSystem {
    private final List<String> log;
    private Step step = () -> {};

    public ScriptedSystem(SystemInfo info, List<String> log) {
        this(info, new Object(), log);
    }

    public ScriptedSystem(SystemInfo info, Object host, List<String> log) {
        super(info, host);
        this.log = log;
    }

    public void step(Step step) {
        this.step = step;
    }

    public int tableCount() {
        return tableCount;
    }

    @Override
    public void run(float delta) {
        log.add(info().host() + "#" + info().method());
        step.run();
    }

    /// What a run does after logging.
    @FunctionalInterface
    public interface Step {
        void run();
    }
}

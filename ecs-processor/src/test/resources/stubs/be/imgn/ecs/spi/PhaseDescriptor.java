package be.imgn.ecs.spi;

import java.util.List;

public abstract class PhaseDescriptor {
    private final String phase;
    private final String group;
    private final List<String> before;
    private final List<String> after;

    protected PhaseDescriptor(String phase, String group, List<String> before, List<String> after) {
        this.phase = phase;
        this.group = group;
        this.before = List.copyOf(before);
        this.after = List.copyOf(after);
    }

    public final String phase() {
        return phase;
    }

    public final String group() {
        return group;
    }

    public final List<String> before() {
        return before;
    }

    public final List<String> after() {
        return after;
    }
}

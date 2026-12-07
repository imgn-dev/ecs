package be.imgn.ecs.spi;

import java.util.List;

public final class SystemInfo extends MemberInfo {
    private final String group;
    private final boolean flush;
    private final List<String> components;
    private final List<String> all;
    private final List<String> none;
    private final List<String> any;
    private final String phase;
    private final float interval;
    private final List<OrderingConstraint> constraints;

    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        this(host, method, declarationIndex, group, false, components);
    }

    public SystemInfo(
            String host, String method, int declarationIndex, String group, boolean flush, String... components) {
        super(host, method, declarationIndex);
        this.group = group;
        this.flush = flush;
        this.components = List.of(components);
        this.all = this.components;
        this.none = List.of();
        this.any = List.of();
        this.phase = group;
        this.interval = 0;
        this.constraints = List.of();
    }

    private SystemInfo(
            SystemInfo info,
            List<String> all,
            List<String> none,
            List<String> any,
            String phase,
            float interval,
            List<OrderingConstraint> constraints) {
        super(info.host(), info.method(), info.declarationIndex());
        this.group = info.group;
        this.flush = info.flush;
        this.components = info.components;
        this.all = all;
        this.none = none;
        this.any = any;
        this.phase = phase;
        this.interval = interval;
        this.constraints = constraints;
    }

    public SystemInfo withAspect(String[] all, String[] none, String[] any) {
        return new SystemInfo(this, List.of(all), List.of(none), List.of(any), phase, interval, constraints);
    }

    public SystemInfo withPhase(String phase) {
        return new SystemInfo(this, all, none, any, phase, interval, constraints);
    }

    public SystemInfo withInterval(float interval) {
        return new SystemInfo(this, all, none, any, phase, interval, constraints);
    }

    public SystemInfo withConstraints(OrderingConstraint... constraints) {
        return new SystemInfo(this, all, none, any, phase, interval, List.of(constraints));
    }

    public String group() {
        return group;
    }

    public boolean flush() {
        return flush;
    }

    public List<String> components() {
        return components;
    }

    public List<String> all() {
        return all;
    }

    public List<String> none() {
        return none;
    }

    public List<String> any() {
        return any;
    }

    public String phase() {
        return phase;
    }

    public float interval() {
        return interval;
    }

    public List<OrderingConstraint> constraints() {
        return constraints;
    }
}

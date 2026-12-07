package be.imgn.ecs.spi;

import java.util.List;

public final class ObserverInfo extends MemberInfo {
    private final ObserverEvent event;
    private final String observed;
    private final List<String> components;
    private final List<String> all;
    private final List<String> none;
    private final List<String> any;
    private final List<String> changed;
    private final List<String> added;
    private final List<String> captured;

    public ObserverInfo(
            String host,
            String method,
            int declarationIndex,
            ObserverEvent event,
            String observed,
            String... components) {
        this(host, method, declarationIndex, event, observed, List.of(components), List.of(components), List.of(),
                List.of(), List.of(), List.of(), List.of());
    }

    private ObserverInfo(
            String host,
            String method,
            int declarationIndex,
            ObserverEvent event,
            String observed,
            List<String> components,
            List<String> all,
            List<String> none,
            List<String> any,
            List<String> changed,
            List<String> added,
            List<String> captured) {
        super(host, method, declarationIndex);
        this.event = event;
        this.observed = observed;
        this.components = components;
        this.all = all;
        this.none = none;
        this.any = any;
        this.changed = changed;
        this.added = added;
        this.captured = captured;
    }

    public ObserverInfo withAspect(String[] all, String[] none, String[] any) {
        return new ObserverInfo(host(), method(), declarationIndex(), event, observed, components, List.of(all),
                List.of(none), List.of(any), changed, added, captured);
    }

    public ObserverInfo withChanges(String[] changed, String[] added) {
        return new ObserverInfo(host(), method(), declarationIndex(), event, observed, components, all, none, any,
                List.of(changed), List.of(added), captured);
    }

    public ObserverInfo withCaptured(String[] captured) {
        return new ObserverInfo(host(), method(), declarationIndex(), event, observed, components, all, none, any,
                changed, added, List.of(captured));
    }

    public ObserverEvent event() {
        return event;
    }

    public String observed() {
        return observed;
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

    public List<String> changed() {
        return changed;
    }

    public List<String> added() {
        return added;
    }

    public List<String> captured() {
        return captured;
    }
}

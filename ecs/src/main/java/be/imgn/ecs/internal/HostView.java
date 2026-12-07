package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.HostHandle;
import org.jspecify.annotations.Nullable;

/// The handle of a host's systems in one group: a view of their positions in the group's order, typed by the host
/// class. Its methods allocate nothing.
///
/// @param <H> the host class
public final class HostView<H> implements HostHandle<H>, Switch {

    private final SystemGroupImpl group;
    private final String host;
    private final int[] indices;
    private final H bean;

    HostView(SystemGroupImpl group, String host, int[] indices, H bean) {
        this.group = group;
        this.host = host;
        this.indices = indices;
        this.bean = requireNonNull(bean, "bean");
    }

    @Override
    public void activate() {
        SystemEntry.checkToggle(group.world());
        set(true);
    }

    @Override
    public void deactivate() {
        SystemEntry.checkToggle(group.world());
        set(false);
    }

    @Override
    public boolean isActive() {
        var active = group.active();
        for (var index : indices) {
            if (!active[index]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public H bean() {
        return bean;
    }

    @Override
    public void set(boolean active) {
        var flags = group.active();
        for (var index : indices) {
            flags[index] = active;
        }
    }

    @Override
    public WorldImpl world() {
        return group.world();
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof HostView<?> view && view.group == group && view.host.equals(host);
    }

    @Override
    public int hashCode() {
        return 31 * group.hashCode() + host.hashCode();
    }

    @Override
    public String toString() {
        return "HostHandle[" + host + " in " + group.name() + "]";
    }
}

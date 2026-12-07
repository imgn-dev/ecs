package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.SystemHandle;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/// The handle of one system: a view of its entry, typed by its host class. Its methods allocate nothing.
///
/// @param <H> the host class
public final class SystemView<H> implements SystemHandle<H>, Switch {

    private final SystemEntry entry;
    private final H bean;

    SystemView(SystemEntry entry, H bean) {
        this.entry = entry;
        this.bean = requireNonNull(bean, "bean");
    }

    @Override
    public void activate() {
        SystemEntry.checkToggle(entry.world());
        entry.active(true);
    }

    @Override
    public void deactivate() {
        SystemEntry.checkToggle(entry.world());
        entry.active(false);
    }

    @Override
    public boolean isActive() {
        return entry.active();
    }

    @Override
    public H bean() {
        return bean;
    }

    @Override
    public Optional<SystemGroup> group() {
        return entry.group();
    }

    @Override
    public void tick(float delta) {
        entry.tick(delta);
    }

    @Override
    public void set(boolean active) {
        entry.active(active);
    }

    @Override
    public WorldImpl world() {
        return entry.world();
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof SystemView<?> view && view.entry == entry;
    }

    @Override
    public int hashCode() {
        return entry.hashCode();
    }

    @Override
    public String toString() {
        return "SystemHandle[" + entry.system().info() + "]";
    }
}

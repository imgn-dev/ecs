package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.Commands;
import be.imgn.ecs.SystemHandle;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The host of `ToggleBenchmark`: a system recording a deactivation and an activation of another one per tick.
@Singleton
final class ToggleHost {
    private @Nullable SystemHandle<ToggleHost> target;
    private int runs;

    void toggled(SystemHandle<ToggleHost> target) {
        this.target = target;
    }

    @ToggleGroup
    void toggle(Commands commands) {
        var target = this.target;
        if (target != null) {
            commands.deactivate(target);
            commands.activate(target);
        }
    }

    @ToggleGroup
    void target() {
        runs++;
    }

    int runs() {
        return runs;
    }
}

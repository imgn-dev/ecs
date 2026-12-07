package be.imgn.ecs.internal;

import be.imgn.ecs.spi.GeneratedSystem;
import org.jspecify.annotations.Nullable;

/// A system of a parallel group, run whole by the participant that takes it, with its buffer recording; an inactive
/// one completes at once.
final class SystemNode implements TickNode {

    private final GeneratedSystem system;
    private final @Nullable CommandBuffer buffer;
    private final boolean[] active;
    private final int index;

    SystemNode(GeneratedSystem system, @Nullable CommandBuffer buffer, boolean[] active, int index) {
        this.system = system;
        this.buffer = buffer;
        this.active = active;
        this.index = index;
    }

    @Override
    public int kind() {
        return PLAIN;
    }

    @Override
    public void run(int participant, float delta) {
        if (!active[index]) {
            return;
        }
        var buffer = this.buffer;
        if (buffer == null) {
            system.run(delta);
            return;
        }
        buffer.recording(true);
        try {
            system.run(delta);
        } finally {
            buffer.recording(false);
        }
    }

    @Override
    public void completed(int participant) {}
}

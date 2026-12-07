package be.imgn.ecs.internal;

/// A command buffer: [CommandBuffer] without
/// padding: the unpadded build's version (`-Punpadded`).
final class PaddedCommandBuffer extends CommandBuffer {

    PaddedCommandBuffer(WorldImpl world, String notRecording, boolean reserved) {
        super(world, notRecording, reserved);
    }
}

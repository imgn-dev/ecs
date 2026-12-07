package be.imgn.ecs.internal;

/// A padded guard task: [GuardTask] without padding: the unpadded build's version (`-Punpadded`).
final class PaddedGuardTask extends GuardTask {

    PaddedGuardTask(Runnable work) {
        super(work);
    }
}

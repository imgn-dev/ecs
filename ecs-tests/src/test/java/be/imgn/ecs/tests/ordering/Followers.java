package be.imgn.ecs.tests.ordering;

import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.components.Follower;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;

/// Eases followers towards their position after every post-update system, although its name sorts first.
public final class Followers {

    private final Recorder recorder;

    @Inject
    public Followers(Recorder recorder) {
        this.recorder = recorder;
    }

    @LateUpdate
    @Writes(Recorder.class)
    void follow(Follower follower, @Read Position position) {
        follower.x += (position.x() - follower.x) * (1 - follower.lag);
        follower.y += (position.y() - follower.y) * (1 - follower.lag);
        recorder.add("Followers.follow");
    }
}

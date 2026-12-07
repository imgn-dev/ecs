package be.imgn.ecs.testing;

/// Entry points of the ecs assertions.
public final class EcsAssertions {

    private EcsAssertions() {}

    /// Starts assertions on a test engine's world.
    ///
    /// @param test the test engine
    /// @return the world's assertions
    public static WorldAssert assertThat(TestEngine test) {
        return new WorldAssert(test);
    }
}

/// Testing support for imgn ecs: a test engine over an injector, and AssertJ assertions on its world and entities.
module be.imgn.ecs.testing {
    requires transitive be.imgn.ecs;
    requires transitive org.assertj.core;
    requires be.imgn.gaia.core;

    exports be.imgn.ecs.testing;
}

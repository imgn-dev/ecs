package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.source;

import javax.tools.JavaFileObject;

/// Components with entity references, the milestone's relationships among them.
final class RelationFixtures {

    /// A relationship with the default policy, its target and a field of data.
    static final JavaFileObject TARGETS = source("example.Targets", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;
            import be.imgn.ecs.Relation;

            @Component
            @Relation
            public class Targets {
                @EntityRef
                public long target;
                public float lockedFor;
            }
            """);

    /// A relationship whose data is an accessor pair.
    static final JavaFileObject TETHER = source("example.Tether", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;
            import be.imgn.ecs.OnTargetDestroyed;
            import be.imgn.ecs.Relation;

            @Component
            @Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
            public abstract class Tether {
                @EntityRef
                public long anchor;

                public abstract float length();

                public abstract void length(float length);
            }
            """);

    /// A relationship that keeps its target's handle when the target dies.
    static final JavaFileObject LAST_ATTACKER = source("example.LastAttacker", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;
            import be.imgn.ecs.OnTargetDestroyed;
            import be.imgn.ecs.Relation;

            @Component
            @Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
            public class LastAttacker {
                @EntityRef
                public long attacker;
            }
            """);

    /// A plain reference, a field: checked and remapped, never indexed.
    static final JavaFileObject OWNER = source("example.Owner", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;

            @Component
            public class Owner {
                @EntityRef
                public long owner;
            }
            """);

    /// A plain reference, an accessor pair.
    static final JavaFileObject HOLDER = source("example.Holder", """
            package example;

            import be.imgn.ecs.Component;
            import be.imgn.ecs.EntityRef;

            @Component
            public interface Holder {
                @EntityRef
                long holder();

                void holder(long holder);
            }
            """);

    private RelationFixtures() {}
}

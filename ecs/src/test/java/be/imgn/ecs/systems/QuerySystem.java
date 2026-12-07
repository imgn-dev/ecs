package be.imgn.ecs.systems;

import be.imgn.ecs.Query;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Queries;
import be.imgn.ecs.spi.SystemInfo;

/// A per-entity system taking a `Query` parameter, hand-written in the generated shape: the query is usable during
/// the loop, its pool reset after each call, and unusable after the loop, even when the body throws.
public final class QuerySystem extends GeneratedSystem {
    private final Query query;
    private Body body = (entity, query) -> {};

    public QuerySystem(SystemInfo info, Query query) {
        super(info, new Object());
        this.query = query;
    }

    public void body(Body body) {
        this.body = body;
    }

    @Override
    public void run(float delta) {
        Queries.begin(query);
        try {
            for (int t = 0, count = tableCount; t < count; t++) {
                var table = tables[t];
                int n = table.size();
                if (n == 0) {
                    continue;
                }
                var entities = table.entities();
                for (int row = 0; row < n; row++) {
                    body.run(entities[row], query);
                    Queries.reset(query);
                }
            }
        } finally {
            Queries.end(query);
        }
    }

    /// What the system's method does for one entity.
    @FunctionalInterface
    public interface Body {
        void run(long entity, Query query);
    }
}

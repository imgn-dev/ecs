package be.imgn.ecs.internal;

import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.ValueUse;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// The access of systems, from their metadata and their provided values, and the conflicts it implies; built at
/// engine build.
///
/// Each system reads and writes keys, interned to ints: components and resource classes from its
/// [be.imgn.ecs.spi.SystemAccess], plus a key per provided value, keyed by the value annotation's binary name, which
/// its provider writes and its consumers read. A no-entity system that does not declare its access is exclusive;
/// value access never lifts that. Two systems conflict when they share a host, when either is exclusive, or when one
/// writes a key the other reads or writes.
public final class Access {

    private final String[] hosts;
    private final BitSet[] reads;
    private final BitSet[] writes;
    private final boolean[] exclusive;

    /// Computes the access of systems.
    ///
    /// @param systems the systems' metadata
    /// @param uses the value uses of every contribution
    public Access(List<SystemInfo> systems, List<ValueUse> uses) {
        var keys = new HashMap<String, Integer>();
        var byMember = new HashMap<String, List<ValueUse>>();
        for (var use : uses) {
            byMember.computeIfAbsent(use.host() + "#" + use.method(), member -> new ArrayList<>())
                    .add(use);
        }
        var count = systems.size();
        hosts = new String[count];
        reads = new BitSet[count];
        writes = new BitSet[count];
        exclusive = new boolean[count];
        for (var i = 0; i < count; i++) {
            var info = systems.get(i);
            var access = info.access();
            hosts[i] = info.host();
            reads[i] = new BitSet();
            writes[i] = new BitSet();
            for (var key : access.writes()) {
                writes[i].set(key(keys, key));
            }
            for (var key : access.reads()) {
                reads[i].set(key(keys, key));
            }
            for (var use : byMember.getOrDefault(info.toString(), List.of())) {
                (use.provides() ? writes[i] : reads[i]).set(key(keys, "value:" + use.value()));
            }
            var noEntity = info.components().isEmpty()
                    && info.all().isEmpty()
                    && info.any().isEmpty();
            exclusive[i] = noEntity && !access.declared();
        }
    }

    private static int key(Map<String, Integer> keys, String key) {
        return keys.computeIfAbsent(key, name -> keys.size());
    }

    /// Tells whether two systems conflict, so that a parallel group never runs them at the same time.
    ///
    /// @param a a system, by its index in the list the access was computed from
    /// @param b another one
    /// @return `true` if they share a host, if either is exclusive, or if one writes a key the other reads
    /// or writes
    public boolean conflict(int a, int b) {
        return hosts[a].equals(hosts[b])
                || exclusive[a]
                || exclusive[b]
                || writes[a].intersects(writes[b])
                || writes[a].intersects(reads[b])
                || writes[b].intersects(reads[a]);
    }
}

package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.$PostRender$$Phase;
import be.imgn.ecs.$PostUpdate$$Phase;
import be.imgn.ecs.$PreRender$$Phase;
import be.imgn.ecs.$PreUpdate$$Phase;
import be.imgn.ecs.Update;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemAccess;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.ValueUse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/// Access, conflicts, and the reduced graph of a parallel group.
class ParallelGraphTest {

    private static final String UPDATE = Update.class.getName();
    private static final Set<PhaseDescriptor> SHIPPED = Set.of(
            new $PreUpdate$$Phase(), new $PostUpdate$$Phase(), new $PreRender$$Phase(), new $PostRender$$Phase());

    private static SystemInfo system(String host, String method, List<String> reads, List<String> writes) {
        return new SystemInfo(host, method, 0, UPDATE, "c.Position")
                .withAccess(new SystemAccess(reads, writes, false, true, false));
    }

    private static SystemInfo noEntity(String host, String method, boolean declared) {
        return new SystemInfo(host, method, 0, UPDATE)
                .withAccess(new SystemAccess(List.of(), List.of(), declared, true, false));
    }

    @Test
    void writersOfOneKeyConflict() {
        var access = new Access(
                List.of(system("a.A", "a", List.of(), List.of("k.K")), system("b.B", "b", List.of(), List.of("k.K"))),
                List.of());
        assertThat(access.conflict(0, 1)).isTrue();
    }

    @Test
    void aReaderConflictsWithAWriterButNotWithAnotherReader() {
        var access = new Access(
                List.of(
                        system("a.A", "a", List.of("k.K"), List.of()),
                        system("b.B", "b", List.of(), List.of("k.K")),
                        system("c.C", "c", List.of("k.K"), List.of())),
                List.of());
        assertThat(access.conflict(0, 1)).isTrue();
        assertThat(access.conflict(1, 0)).isTrue();
        assertThat(access.conflict(0, 2)).isFalse();
    }

    @Test
    void systemsOfOneHostAlwaysConflict() {
        var access = new Access(
                List.of(system("a.A", "a", List.of(), List.of("k.K")), system("a.A", "b", List.of(), List.of("l.L"))),
                List.of());
        assertThat(access.conflict(0, 1)).isTrue();
    }

    @Test
    void aNoEntitySystemIsExclusiveUntilItDeclaresItsAccess() {
        var access = new Access(
                List.of(
                        noEntity("a.A", "a", false),
                        system("b.B", "b", List.of(), List.of("k.K")),
                        noEntity("c.C", "c", true)),
                List.of());
        assertThat(access.conflict(0, 1)).isTrue();
        assertThat(access.conflict(0, 2)).isTrue();
        assertThat(access.conflict(1, 2)).isFalse();
    }

    @Test
    void aProviderWritesItsValueAndStaysExclusiveAConsumerReadsIt() {
        var uses = List.of(
                new ValueUse("a.A", "provide", "v.V", ColumnKind.INT, "int", true, false),
                new ValueUse("b.B", "consume", "v.V", ColumnKind.INT, "int", false, false),
                new ValueUse("c.C", "provide", "w.W", ColumnKind.INT, "int", true, false));
        var access = new Access(
                List.of(
                        noEntity("a.A", "provide", false),
                        system("b.B", "consume", List.of(), List.of()),
                        noEntity("c.C", "provide", true),
                        system("d.D", "other", List.of(), List.of())),
                uses);
        assertThat(access.conflict(0, 3)).isTrue();
        assertThat(access.conflict(1, 2)).isFalse();
        assertThat(access.conflict(2, 3)).isFalse();
        var declared = new Access(
                List.of(noEntity("a.A", "provide", true), system("b.B", "consume", List.of(), List.of())), uses);
        assertThat(declared.conflict(0, 1)).isTrue();
    }

    @Test
    void conflictEdgesFollowTheDefinedOrder() {
        // b.B and c.C write one key; c.C runs before a.A, but b.B still precedes c.C in the defined order, so the
        // conflict edge goes from b.B to c.C.
        var systems = List.of(
                system("a.A", "a", List.of(), List.of("x.X")),
                system("b.B", "b", List.of(), List.of("k.K")),
                system("c.C", "c", List.of(), List.of("k.K"))
                        .withConstraints(new OrderingConstraint(true, "a.A", "a")));
        var schedule = new Schedule(systems, SHIPPED);
        var graph = new ParallelGraph(schedule.graph(UPDATE), new Access(systems, List.of()));
        var nodes = graph.nodes();
        var c = indexOf(nodes, 2);
        var b = indexOf(nodes, 1);
        assertThat(b).isLessThan(c);
        assertThat(successors(graph, b)).contains(c);
        assertThat(successors(graph, c)).doesNotContain(b);
    }

    @RepeatedTest(200)
    void theReductionKeepsReachabilityWithNoRedundantEdge() {
        var random = new Random();
        var count = 1 + random.nextInt(64);
        var edges = new ArrayList<int[]>();
        for (var a = 0; a < count; a++) {
            for (var b = a + 1; b < count; b++) {
                if (random.nextInt(5) == 0) {
                    edges.add(new int[] {a, b});
                }
            }
        }
        var nodes = new int[count];
        Arrays.fill(nodes, -1);
        var start = new int[count + 1];
        for (var edge : edges) {
            start[edge[0] + 1]++;
        }
        for (var node = 0; node < count; node++) {
            start[node + 1] += start[node];
        }
        var next = start.clone();
        var successors = new int[edges.size()];
        for (var edge : edges) {
            successors[next[edge[0]]++] = edge[1];
        }
        var graph =
                new ParallelGraph(new Schedule.GroupGraph(nodes, start, successors), new Access(List.of(), List.of()));
        var original = closure(count, start, successors);
        var reducedStart = graph.successorStart();
        var reduced = graph.successors();
        assertThat(closure(count, reducedStart, reduced)).isEqualTo(original);
        for (var node = 0; node < count; node++) {
            for (var i = reducedStart[node]; i < reducedStart[node + 1]; i++) {
                var target = reduced[i];
                // Kept only if no other successor of node reaches the target.
                for (var j = reducedStart[node]; j < reducedStart[node + 1]; j++) {
                    if (j != i) {
                        assertThat(original[reduced[j]].get(target)).isFalse();
                    }
                }
            }
        }
    }

    private static BitSet[] closure(int count, int[] start, int[] successors) {
        var reach = new BitSet[count];
        for (var node = count - 1; node >= 0; node--) {
            reach[node] = new BitSet(count);
            for (var i = start[node]; i < start[node + 1]; i++) {
                reach[node].set(successors[i]);
                reach[node].or(reach[successors[i]]);
            }
        }
        return reach;
    }

    private static int indexOf(int[] nodes, int system) {
        for (var i = 0; i < nodes.length; i++) {
            if (nodes[i] == system) {
                return i;
            }
        }
        throw new AssertionError("no node of system " + system);
    }

    private static List<Integer> successors(ParallelGraph graph, int node) {
        var start = graph.successorStart();
        var successors = graph.successors();
        var list = new ArrayList<Integer>();
        for (var i = start[node]; i < start[node + 1]; i++) {
            list.add(successors[i]);
        }
        return list;
    }
}

package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Store;
import be.imgn.ecs.components.Bond;
import be.imgn.ecs.components.Grudge;
import be.imgn.ecs.components.Leash;
import be.imgn.ecs.components.Link;
import be.imgn.ecs.components.LinkDescriptor;
import be.imgn.ecs.components.LinkStore;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.components.Ref;
import be.imgn.ecs.components.RefDescriptor;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/// The reverse index of relationships, the reference checks of immediate adds, remapping and dead targets at a flush,
/// and the policies on target destruction, with hand-written relationship descriptors.
class RelationsTest {

    private final WorldImpl world = WorldImplTest.world(
            LinkDescriptor.leash(),
            LinkDescriptor.bond(),
            LinkDescriptor.grudge(),
            new RefDescriptor(),
            new PositionDescriptor());

    private int id(Class<?> component) {
        return world.componentId(component.getName());
    }

    private static <L extends Link> L link(L link, long target) {
        link.target = target;
        return link;
    }

    private static Leash leash(long target) {
        return link(new Leash(), target);
    }

    private static Bond bond(long target) {
        return link(new Bond(), target);
    }

    private static Grudge grudge(long target) {
        return link(new Grudge(), target);
    }

    private static Ref ref(long owner) {
        var ref = new Ref();
        ref.owner = owner;
        return ref;
    }

    private List<Long> sources(Class<?> relation, long target) {
        var sources = new ArrayList<Long>();
        for (var source = world.firstSource(id(relation), target);
                source != 0L;
                source = world.nextSource(id(relation), source)) {
            sources.add(source);
        }
        return sources;
    }

    private long target(long entity, Class<?> relation) {
        return world.target(world.tableOf(entity), world.rowOf(entity), id(relation));
    }

    private long owner(long entity) {
        var table = world.tableOf(entity);
        return table.longs(table.column(id(Ref.class)))[world.rowOf(entity)];
    }

    private CommandBuffer buffer() {
        var buffer = CommandBuffer.newBuffer(world);
        buffer.recording(true);
        return buffer;
    }

    private void flush(CommandBuffer... buffers) {
        world.flusher().flush(buffers, 0, buffers.length);
    }

    @SuppressWarnings("unchecked")
    private <L extends Link> LinkStore<L> store(Class<L> relation, CommandBuffer owner) {
        var descriptor = (LinkDescriptor<L>) world.descriptors()[id(relation)];
        return new LinkStore<>(world.support(), id(relation), false, owner.commands(), descriptor);
    }

    // Records a Ref the way a generated store does: copied into the buffer's row, then checked.
    private void recordRef(CommandBuffer buffer, long entity, long owner) {
        var table = buffer.recordAdd(entity, id(Ref.class));
        world.descriptors()[id(Ref.class)].copyIn(ref(owner), table, 0, table.size() - 1);
    }

    @Test
    void sourcesAreWalkedMostRecentlyLinkedFirst() {
        var target = world.create();
        var a = world.create();
        var b = world.create();
        var c = world.create();

        world.add(a, leash(target));
        world.add(b, leash(target));
        world.add(c, leash(target));

        assertThat(sources(Leash.class, target)).containsExactly(c, b, a);
        assertThat(sources(Leash.class, a)).isEmpty();
    }

    @Test
    void unlinkingAHeadAMiddleOrATailKeepsTheRestOfTheList() {
        var target = world.create();
        var a = world.create();
        var b = world.create();
        var c = world.create();
        var d = world.create();
        world.add(a, leash(target));
        world.add(b, leash(target));
        world.add(c, leash(target));

        world.remove(b, Leash.class);
        assertThat(sources(Leash.class, target)).containsExactly(c, a);
        world.remove(c, Leash.class);
        assertThat(sources(Leash.class, target)).containsExactly(a);
        world.add(d, leash(target));
        assertThat(sources(Leash.class, target)).containsExactly(d, a);
        world.destroy(a);
        assertThat(sources(Leash.class, target)).containsExactly(d);
        world.remove(d, Leash.class);
        assertThat(sources(Leash.class, target)).isEmpty();
    }

    @Test
    void reTargetingRelinksAtTheHeadOfTheNewList() {
        var first = world.create();
        var second = world.create();
        var a = world.create();
        var b = world.create();
        var c = world.create();
        world.add(a, leash(first));
        world.add(b, leash(first));
        world.add(c, leash(second));

        world.add(a, leash(second));

        assertThat(sources(Leash.class, first)).containsExactly(b);
        assertThat(sources(Leash.class, second)).containsExactly(a, c);
        assertThat(target(a, Leash.class)).isEqualTo(second);
    }

    @Test
    void anAddWithAnUnchangedTargetKeepsTheSourceInPlaceAndWritesTheOtherMembers() {
        var target = world.create();
        var a = world.create();
        var b = world.create();
        var c = world.create();
        world.add(a, leash(target));
        world.add(b, leash(target));
        world.add(c, leash(target));
        var again = leash(target);
        again.weight = 5f;

        world.add(b, again);

        assertThat(sources(Leash.class, target)).containsExactly(c, b, a);
        var read = new Leash();
        world.relationStore(Leash.class).read(b, read);
        assertThat(read.weight).isEqualTo(5f);
    }

    @Test
    void theIndexIsCreatedOnTheFirstLinkSizedToTheRecordsAndGrowsWithThem() {
        var target = world.create();
        var a = world.create();
        world.add(a, ref(target));
        world.destroy(a);
        assertThat(world.relations()).isNull();

        var first = world.create();
        world.add(first, leash(target));

        var relations = requireNonNull(world.relations());
        assertThat(relations.length(id(Leash.class))).isEqualTo(world.records().capacity());
        assertThat(relations.linked(id(Bond.class))).isFalse();
        var created = new ArrayList<Long>();
        for (var i = 0; i < 100; i++) {
            created.add(world.create());
        }
        var last = created.getLast();
        world.add(last, leash(target));
        assertThat(relations.length(id(Leash.class))).isEqualTo(world.records().capacity());
        assertThat(world.records().capacity()).isGreaterThan(100);
        assertThat(sources(Leash.class, target)).containsExactly(last, first);
    }

    @Test
    void theRemovePolicyRemovesTheRelationshipFromEachSource() {
        var target = world.create();
        var a = world.create();
        var b = world.create();
        world.add(a, leash(target));
        world.add(b, leash(target));
        world.add(b, world.newValue(Position.class));

        world.destroy(target);

        assertThat(world.has(a, Leash.class)).isFalse();
        assertThat(world.has(b, Leash.class)).isFalse();
        assertThat(world.has(b, Position.class)).isTrue();
        assertThat(world.entityCount()).isEqualTo(2);
    }

    @Test
    void theDestroySourcePolicyCascadesBreadthFirstOverSeveralLevels() {
        var root = world.create();
        var child = world.create();
        var other = world.create();
        var grandchild = world.create();
        var bystander = world.create();
        world.add(child, bond(root));
        world.add(other, bond(root));
        world.add(grandchild, bond(child));
        world.add(bystander, leash(grandchild));

        world.destroy(root);

        assertThat(world.isAlive(child)).isFalse();
        assertThat(world.isAlive(other)).isFalse();
        assertThat(world.isAlive(grandchild)).isFalse();
        assertThat(world.isAlive(bystander)).isTrue();
        assertThat(world.has(bystander, Leash.class)).isFalse();
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void theNonePolicyKeepsTheStaleValueUnlinked() {
        var target = world.create();
        var a = world.create();
        world.add(a, grudge(target));

        world.destroy(target);

        assertThat(world.has(a, Grudge.class)).isTrue();
        assertThat(target(a, Grudge.class)).isEqualTo(target);
        assertThatThrownBy(() -> world.nextSource(id(Grudge.class), a))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not linked as a source of " + Grudge.class.getName());
    }

    @Test
    void aRecycledTargetIndexHasNoSourcesAndAStaleSourceNeverEditsItsList() {
        var target = world.create();
        var stale = world.create();
        world.add(stale, grudge(target));
        world.destroy(target);
        var reused = world.create();
        assertThat(EntityRecords.index(reused)).isEqualTo(EntityRecords.index(target));
        assertThat(sources(Grudge.class, reused)).isEmpty();
        assertThat(world.firstSource(id(Grudge.class), target)).isZero();

        var fresh = world.create();
        world.add(fresh, grudge(reused));
        world.remove(stale, Grudge.class);
        world.add(stale, grudge(reused));
        world.destroy(stale);

        assertThat(sources(Grudge.class, reused)).containsExactly(fresh);
    }

    @Test
    void anEntityThatIsItsOwnTargetIsDestroyedOnce() {
        var self = world.create();
        var bystander = world.create();
        world.add(self, bond(self));
        world.add(bystander, bond(self));

        world.destroy(self);

        assertThat(world.isAlive(self)).isFalse();
        assertThat(world.isAlive(bystander)).isFalse();
        assertThat(world.entityCount()).isZero();
    }

    @Test
    void aChainOf100kBondsIsDestroyedThroughTheWorklistWithoutRecursion() {
        var root = world.create();
        var previous = root;
        for (var i = 0; i < 100_000; i++) {
            var next = world.create();
            world.add(next, bond(previous));
            previous = next;
        }
        var spare = world.create();

        world.destroy(root);

        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(world.isAlive(spare)).isTrue();
        var relations = requireNonNull(world.relations());
        assertThat(relations.workCapacity()).isEqualTo(world.records().capacity());
    }

    @Test
    void anImmediateAddRejectsAProvisionalReferenceAndLeavesTheEntityUnchanged() {
        var entity = world.create();
        var provisional = buffer().commands().create();

        assertThatThrownBy(() -> world.add(entity, leash(provisional)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provisional handle");
        assertThatThrownBy(() -> world.add(entity, ref(provisional)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Entity reference " + provisional + " of a " + Ref.class.getName());

        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
        assertThat(world.relations()).isNull();
    }

    @Test
    void anImmediateAddRejectsADeadOrZeroTargetAndLeavesTheEntityUnchanged() {
        var target = world.create();
        var dead = world.create();
        world.destroy(dead);
        var entity = world.create();
        world.add(entity, leash(target));
        var table = world.tableOf(entity);

        assertThatThrownBy(() -> world.add(world.create(), leash(0L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The target 0 of a " + Leash.class.getName() + " value is not alive");
        assertThatThrownBy(() -> world.add(entity, leash(dead)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");

        assertThat(world.tableOf(entity)).isSameAs(table);
        assertThat(target(entity, Leash.class)).isEqualTo(target);
        assertThat(sources(Leash.class, target)).containsExactly(entity);
    }

    @Test
    void aValueLessAddOfARelationshipThrows() {
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, Leash.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A relationship is added with a value: " + Leash.class.getName());
        assertThatThrownBy(() -> world.support().addDefault(entity, id(Leash.class)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.relationStore(Leash.class).add(entity))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(world.has(entity, Leash.class)).isFalse();
    }

    @Test
    void provisionalReferencesAreRemappedAtTheFlushAndRelationshipsLinked() {
        var buffer = buffer();
        var leashes = store(Leash.class, buffer);
        var parent = buffer.commands().create();
        var child = buffer.commands().create();
        leashes.add(buffer.commands(), child, leash(parent));
        recordRef(buffer, child, parent);
        buffer.recording(false);

        flush(buffer);

        var realParent = buffer.resolvedHandle(0);
        var realChild = buffer.resolvedHandle(1);
        assertThat(target(realChild, Leash.class)).isEqualTo(realParent);
        assertThat(owner(realChild)).isEqualTo(realParent);
        assertThat(sources(Leash.class, realParent)).containsExactly(realChild);
    }

    @Test
    void aValueNamingItsOwnNewEntityResolves() {
        var buffer = buffer();
        var bonds = store(Bond.class, buffer);
        var self = buffer.commands().create();
        bonds.add(buffer.commands(), self, bond(self));
        buffer.recording(false);

        flush(buffer);

        var real = buffer.resolvedHandle(0);
        assertThat(target(real, Bond.class)).isEqualTo(real);
        assertThat(sources(Bond.class, real)).containsExactly(real);
    }

    @Test
    void aProvisionalTargetOfAnEarlierBufferResolvesAndOfALaterOneThrows() {
        var first = buffer();
        var second = buffer();
        var parent = first.commands().create();
        var child = second.commands().create();
        store(Leash.class, second).add(second.commands(), child, leash(parent));
        first.recording(false);
        second.recording(false);

        flush(first, second);

        var realParent = first.resolvedHandle(0);
        assertThat(sources(Leash.class, realParent)).containsExactly(second.resolvedHandle(0));

        var early = buffer();
        var late = buffer();
        var lateParent = late.commands().create();
        var earlyChild = early.commands().create();
        store(Leash.class, early).add(early.commands(), earlyChild, leash(lateParent));
        early.recording(false);
        late.recording(false);
        assertThatThrownBy(() -> flush(early, late))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is used before the buffer that created it is applied");
    }

    @Test
    void coalescedRunsLinkAddsAndUnlinkRemoves() {
        var target = world.create();
        var existing = world.create();
        var buffer = buffer();
        var leashes = store(Leash.class, buffer);
        var created = buffer.commands().create();
        leashes.add(buffer.commands(), created, leash(target));
        buffer.recordAdd(created, id(Position.class));
        leashes.add(buffer.commands(), existing, leash(target));
        buffer.recordAdd(existing, id(Position.class));
        buffer.recording(false);
        flush(buffer);
        var real = buffer.resolvedHandle(0);
        assertThat(sources(Leash.class, target)).containsExactly(existing, real);

        var removal = buffer();
        removal.recordRemove(existing, id(Leash.class));
        removal.recordRemove(existing, id(Position.class));
        removal.recording(false);
        flush(removal);

        assertThat(sources(Leash.class, target)).containsExactly(real);
        assertThat(world.tableOf(existing)).isSameAs(world.tables().root());
    }

    @Test
    void anAddWhoseTargetDiedEarlierInTheFlushAppliesItsPolicy() {
        var target = world.create();
        var fresh = world.create();
        var linked = world.create();
        var other = world.create();
        world.add(linked, leash(other));
        world.add(linked, grudge(other));
        world.add(linked, bond(other));
        var doomed = world.create();
        var buffer = buffer();
        buffer.commands().destroy(target);
        store(Leash.class, buffer).add(buffer.commands(), fresh, leash(target));
        store(Leash.class, buffer).add(buffer.commands(), linked, leash(target));
        store(Grudge.class, buffer).add(buffer.commands(), linked, grudge(target));
        store(Grudge.class, buffer).add(buffer.commands(), fresh, grudge(target));
        store(Bond.class, buffer).add(buffer.commands(), doomed, bond(target));
        buffer.recordAdd(doomed, id(Position.class));
        buffer.recording(false);

        flush(buffer);

        assertThat(world.has(fresh, Leash.class)).isFalse();
        assertThat(world.has(linked, Leash.class)).isFalse();
        assertThat(world.has(linked, Grudge.class)).isTrue();
        assertThat(target(linked, Grudge.class)).isEqualTo(target);
        assertThat(target(fresh, Grudge.class)).isEqualTo(target);
        assertThatThrownBy(() -> world.nextSource(id(Grudge.class), fresh))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(sources(Grudge.class, other)).isEmpty();
        assertThat(sources(Leash.class, other)).isEmpty();
        assertThat(sources(Bond.class, other)).containsExactly(linked);
        assertThat(world.isAlive(doomed)).isFalse();
    }

    @Test
    void aProvisionalHandleKeptPastItsFlushIsRejectedWhenRecordedAndDropped() {
        var buffer = buffer();
        var kept = buffer.commands().create();
        buffer.recording(false);
        flush(buffer);
        buffer.recording(true);
        buffer.commands().create();
        buffer.commands().create();
        var entity = world.create();
        var size = buffer.size();

        assertThatThrownBy(() -> store(Leash.class, buffer).add(buffer.commands(), entity, leash(kept)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is stale");
        assertThat(buffer.size()).isEqualTo(size);
        assertThatThrownBy(() -> world.support().checkReference(buffer.commands(), Long.MIN_VALUE | 1L << 40))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recordingIntoABufferThatDoesNotRecordThrowsBeforeTheReferenceCheck() {
        var buffer = buffer();
        var provisional = buffer.commands().create();
        var stopped = buffer();
        stopped.recording(false);
        var entity = world.create();

        assertThatThrownBy(() -> store(Leash.class, stopped).add(stopped.commands(), entity, leash(provisional)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(stopped.size()).isZero();
    }

    @Test
    void walksRejectProvisionalAndDeadHandles() {
        var provisional = buffer().commands().create();
        var dead = world.create();
        world.destroy(dead);
        var lonely = world.create();
        world.add(lonely, world.newValue(Position.class));

        assertThatThrownBy(() -> world.firstSource(id(Leash.class), provisional))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(world.firstSource(id(Leash.class), dead)).isZero();
        assertThatThrownBy(() -> world.nextSource(id(Leash.class), dead))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not alive");
        assertThatThrownBy(() -> world.nextSource(id(Leash.class), lonely))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not linked");
    }

    @Test
    void relationStoreReturnsTheStoreOfARelationshipOnly() {
        Store<Leash> store = world.store(Leash.class);
        var entity = world.create();

        assertThat(world.relationStore(Leash.class)).isSameAs(store);
        assertThatThrownBy(() -> world.relationStore(Position.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(Position.class.getName() + " is not a @Relation component");
        assertThatThrownBy(() -> world.relationStore(Ref.class)).isInstanceOf(IllegalArgumentException.class);
        world.ticking(true);
        try {
            assertThatThrownBy(() -> world.relationStore(Leash.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("during a tick");
            assertThatThrownBy(() -> store.read(entity, new Leash())).isInstanceOf(IllegalStateException.class);
        } finally {
            world.ticking(false);
        }
        world.observerDepth(1);
        try {
            assertThatThrownBy(() -> world.relationStore(Leash.class))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("from an observer");
        } finally {
            world.observerDepth(0);
        }
    }

    @Test
    void writeLeavesTheTargetAlone() {
        var target = world.create();
        var other = world.create();
        var entity = world.create();
        world.add(entity, leash(target));
        var write = leash(other);
        write.weight = 3f;

        world.relationStore(Leash.class).write(entity, write);

        var read = new Leash();
        world.relationStore(Leash.class).read(entity, read);
        assertThat(read.target).isEqualTo(target);
        assertThat(read.weight).isEqualTo(3f);
        assertThat(sources(Leash.class, target)).containsExactly(entity);
    }

    @Test
    void theDescriptorChecksItsReferenceMetadata() {
        var columns = new ColumnKind[] {ColumnKind.LONG, ColumnKind.FLOAT};

        assertThatThrownBy(() -> new Probe(columns, new boolean[] {true}, 0, OnTargetDestroyed.REMOVE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entityRefs has 1 elements for 2 columns");
        assertThatThrownBy(() -> new Probe(columns, new boolean[] {false, true}, -1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Column 1 is an entity reference but not a long column");
        assertThatThrownBy(() -> new Probe(columns, new boolean[] {false, false}, 0, OnTargetDestroyed.REMOVE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("relationTarget 0");
        assertThatThrownBy(() -> new Probe(columns, new boolean[] {true, false}, 2, OnTargetDestroyed.REMOVE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Probe(columns, new boolean[] {true, false}, 0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("onTargetDestroyed");
        assertThatThrownBy(() -> new Probe(columns, new boolean[] {true, false}, -1, OnTargetDestroyed.NONE))
                .isInstanceOf(IllegalArgumentException.class);

        var relation = new Probe(columns, new boolean[] {true, false}, 0, OnTargetDestroyed.NONE);
        assertThat(relation.entityRef(0)).isTrue();
        assertThat(relation.entityRef(1)).isFalse();
        assertThat(relation.relationTarget()).isZero();
        assertThat(relation.onTargetDestroyed()).isEqualTo(OnTargetDestroyed.NONE);
        assertThatThrownBy(() -> relation.entityRef(2)).isInstanceOf(IndexOutOfBoundsException.class);
        var plain = new PositionDescriptor();
        assertThat(plain.entityRef(0)).isFalse();
        assertThat(plain.relationTarget()).isEqualTo(-1);
        assertThat(plain.onTargetDestroyed()).isNull();
    }

    private static final class Probe extends ComponentDescriptor {

        Probe(ColumnKind[] columns, boolean[] entityRefs, int target, @Nullable OnTargetDestroyed policy) {
            super(Link.class, columns, entityRefs, target, policy);
        }

        @Override
        public long layoutHash() {
            return 0x5eed000000000007L;
        }

        @Override
        public Object newValue() {
            return new Link();
        }

        @Override
        public void copyIn(Object value, Table table, int column, int row) {}

        @Override
        public void copyOut(Table table, int column, int row, Object into) {}

        @Override
        public Store<?> newStore(StoreSupport support, int componentId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Object[] newReferenceColumn(int column, int capacity) {
            throw new UnsupportedOperationException();
        }
    }
}

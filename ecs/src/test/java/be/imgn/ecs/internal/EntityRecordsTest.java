package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class EntityRecordsTest {

    private final EntityRecords records = new EntityRecords();

    private long create() {
        var entity = records.allocate();
        records.place(EntityRecords.index(entity), 0, 0);
        return entity;
    }

    @Test
    void handlesPackTheGenerationAboveTheIndex() {
        var first = create();
        var second = create();

        assertThat(first).isEqualTo(1L << 32);
        assertThat(second).isEqualTo(1L << 32 | 1);
        assertThat(EntityRecords.index(second)).isEqualTo(1);
    }

    @Test
    void neverIssuesZeroNorSetsBit63() {
        var handles = new HashSet<Long>();
        for (var i = 0; i < 1_000; i++) {
            var entity = create();
            handles.add(entity);
            if (i % 3 == 0) {
                records.free(EntityRecords.index(entity));
            }
        }

        assertThat(handles)
                .doesNotContain(0L)
                .allSatisfy(handle -> assertThat(handle).isPositive());
        assertThat(records.isAlive(0L)).isFalse();
    }

    @Test
    void recyclesAFreedIndexWithTheNextGeneration() {
        var first = create();
        records.free(EntityRecords.index(first));

        var second = create();

        assertThat(EntityRecords.index(second)).isEqualTo(EntityRecords.index(first));
        assertThat(second >>> 32).isEqualTo((first >>> 32) + 1);
        assertThat(records.isAlive(second)).isTrue();
    }

    @Test
    void rejectsStaleHandles() {
        var first = create();
        records.free(EntityRecords.index(first));
        create();

        assertThat(records.isAlive(first)).isFalse();
    }

    @Test
    void rejectsAForgedHandleCarryingAFreedIndexNextGeneration() {
        var entity = create();
        records.free(EntityRecords.index(entity));

        var forged = entity + (1L << 32);

        assertThat(records.isAlive(forged)).isFalse();
    }

    @Test
    void rejectsHandlesOutsideTheIssuedIndices() {
        create();

        assertThat(records.isAlive(1L << 32 | 1)).isFalse();
        assertThat(records.isAlive(-1L)).isFalse();
        assertThat(records.isAlive(Long.MIN_VALUE | 1L << 32)).isFalse();
    }

    @Test
    void retiresAnIndexAtTheLastGeneration() {
        var entity = create();
        var index = EntityRecords.index(entity);
        records.setGeneration(index, EntityRecords.MAX_GENERATION);
        var last = (long) EntityRecords.MAX_GENERATION << 32 | index;
        assertThat(records.isAlive(last)).isTrue();

        records.free(index);
        var next = create();

        assertThat(EntityRecords.index(next)).isNotEqualTo(index);
        assertThat(records.isAlive(last)).isFalse();
        assertThat(next).isPositive();
    }

    @Test
    void countsLiveEntitiesAndGrows() {
        for (var i = 0; i < 100; i++) {
            create();
        }
        records.free(5);

        assertThat(records.alive()).isEqualTo(99);
    }

    @Test
    void remembersTableAndRow() {
        var entity = records.allocate();
        var index = EntityRecords.index(entity);
        records.place(index, 3, 7);
        records.moveTo(index, 2);

        assertThat(records.table(index)).isEqualTo(3);
        assertThat(records.row(index)).isEqualTo(2);
    }
}

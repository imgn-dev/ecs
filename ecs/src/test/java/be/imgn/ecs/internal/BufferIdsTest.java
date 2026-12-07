package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BufferIdsTest {

    private final WorldImpl world = Fixtures.world();

    @Test
    void issuesIdsInOrderAndNeverReusesARetiredOne() {
        var ids = new BufferIds();
        var first = CommandBuffer.newBuffer(world);
        var second = CommandBuffer.newBuffer(world);

        assertThat(ids.issue(first)).isZero();
        assertThat(ids.issue(second)).isEqualTo(1);
        ids.retire(0);
        for (var i = 0; i < 40; i++) {
            assertThat(ids.issue(first)).isEqualTo(i + 2);
        }

        assertThat(ids.get(0)).isNull();
        assertThat(ids.get(1)).isSameAs(second);
        assertThat(ids.get(41)).isSameAs(first);
        assertThat(ids.get(42)).isNull();
        assertThat(ids.get(-1)).isNull();
    }

    @Test
    void exhaustionThrows() {
        var ids = new BufferIds();
        var buffer = CommandBuffer.newBuffer(world);
        ids.next(Integer.MAX_VALUE - 1);

        assertThat(ids.issue(buffer)).isEqualTo(Integer.MAX_VALUE - 1);
        assertThat(ids.available()).isTrue();
        assertThat(ids.issue(buffer)).isEqualTo(Integer.MAX_VALUE);
        assertThat(ids.available()).isFalse();
        assertThatThrownBy(() -> ids.issue(buffer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");
        assertThat(ids.get(Integer.MAX_VALUE)).isSameAs(buffer);
        assertThat(ids.get(0)).isNull();
        assertThatThrownBy(() -> ids.next(0)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theCommandsBridgeIsInstalledOnce() {
        var access = ApiAccess.commands();
        var buffer = CommandBuffer.newBuffer(world);

        assertThat(access.buffer(buffer.commands())).isSameAs(buffer);
        assertThatThrownBy(() -> ApiAccess.commands(access))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already installed");
    }
}

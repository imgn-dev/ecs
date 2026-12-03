package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class IntIntMapTest {

    private final IntIntMap map = new IntIntMap();

    @Test
    void storesAndReplacesValues() {
        map.put(3, 30);
        map.put(3, 31);
        map.put(0, -5);

        assertThat(map.get(3)).isEqualTo(31);
        assertThat(map.get(0)).isEqualTo(-5);
        assertThat(map.size()).isEqualTo(2);
    }

    @Test
    void reportsMissingKeys() {
        map.put(1, 10);

        assertThat(map.getOrDefault(2, -1)).isEqualTo(-1);
        assertThatThrownBy(() -> map.get(2)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void keepsEveryKeyWhenItGrows() {
        for (var key = 0; key < 1_000; key++) {
            map.put(key * 7, key);
        }

        assertThat(map.size()).isEqualTo(1_000);
        for (var key = 0; key < 1_000; key++) {
            assertThat(map.get(key * 7)).isEqualTo(key);
        }
        assertThat(map.getOrDefault(1, -1)).isEqualTo(-1);
    }
}

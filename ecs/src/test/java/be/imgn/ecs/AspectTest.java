package be.imgn.ecs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AspectTest {

    @Test
    void collectsItsThreeSets() {
        var aspect = Aspect.with(A.class).without(B.class).withAny(C.class).without(A.class);

        assertThat(aspect.required()).containsExactly(A.class);
        assertThat(aspect.excluded()).containsExactly(B.class, A.class);
        assertThat(aspect.alternatives()).containsExactly(C.class);
        assertThat(Aspect.with().required()).isEmpty();
        assertThat(aspect.toString()).contains("with=[", "without=[", "withAny=[", A.class.getName());
    }

    @Test
    void isImmutable() {
        var base = Aspect.with(A.class);
        base.without(B.class);

        assertThat(base.excluded()).isEmpty();
        assertThatThrownBy(() -> base.required().add(B.class)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsEmptyExclusionsAndAlternatives() {
        assertThatThrownBy(() -> Aspect.with(A.class).without())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("without needs at least one component");
        assertThatThrownBy(() -> Aspect.with(A.class).withAny())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("withAny needs at least one component");
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsNulls() {
        assertThatThrownBy(() -> Aspect.with((Class<?>[]) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Aspect.with(A.class, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Aspect.with(A.class).without(B.class, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void equalsIgnoresOrderAndDuplicates() {
        var first = Aspect.with(A.class, B.class).without(C.class).withAny(A.class, B.class);
        var second = Aspect.with(B.class, A.class, B.class)
                .withAny(B.class)
                .without(C.class, C.class)
                .withAny(A.class);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    @Test
    void differsWhenASetDiffers() {
        var base = Aspect.with(A.class).without(B.class).withAny(C.class);

        assertThat(base)
                .isNotEqualTo(Aspect.with(A.class, C.class).without(B.class).withAny(C.class))
                .isNotEqualTo(Aspect.with(A.class).without(B.class, C.class).withAny(C.class))
                .isNotEqualTo(Aspect.with(A.class).without(B.class).withAny(C.class, A.class))
                .isNotEqualTo(Aspect.with(A.class).without(C.class).withAny(B.class))
                .isNotEqualTo(Aspect.with(A.class, B.class).withAny(C.class))
                .isNotEqualTo(Aspect.with().without(B.class).withAny(C.class, A.class))
                .isNotEqualTo("not an aspect");
        assertThat(Aspect.with(A.class)).isNotEqualTo(Aspect.with().withAny(A.class));
    }

    private static final class A {}

    private static final class B {}

    private static final class C {}
}

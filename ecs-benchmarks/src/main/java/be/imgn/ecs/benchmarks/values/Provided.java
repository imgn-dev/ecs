package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.ValueAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The values of the milestone 6 benchmarks.
final class Provided {

    private Provided() {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(float.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface AccessorAlpha {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(float.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface FieldAlpha {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(Camera.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface AccessorCamera {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(Camera.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface FieldCamera {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(Camera.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface AccessorNullableCamera {}

    /// A value of the milestone 6 benchmarks.
    @ValueAnnotation(Camera.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface FieldNullableCamera {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(int.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch0 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(long.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch1 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(float.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch2 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(double.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch3 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(boolean.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch4 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(byte.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch5 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(short.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch6 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(char.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch7 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(int.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch8 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(long.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch9 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(float.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch10 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(double.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch11 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(boolean.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch12 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(byte.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch13 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(short.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch14 {}

    /// A value of `ProviderDispatchBenchmark`.
    @ValueAnnotation(char.class)
    @Target({ElementType.METHOD, ElementType.PARAMETER})
    @interface Dispatch15 {}
}

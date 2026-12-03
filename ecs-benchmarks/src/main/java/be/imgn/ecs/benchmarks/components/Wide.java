package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A wide component, in the accessor shape: sixteen `float` members, of which the `WIDE` workload reads one.
@Component
public interface Wide {
    /// Returns member 0.
    ///
    /// @return member 0
    float f00();

    /// Sets member 0.
    ///
    /// @param f00 member 0
    void f00(float f00);

    /// Returns member 1.
    ///
    /// @return member 1
    float f01();

    /// Sets member 1.
    ///
    /// @param f01 member 1
    void f01(float f01);

    /// Returns member 2.
    ///
    /// @return member 2
    float f02();

    /// Sets member 2.
    ///
    /// @param f02 member 2
    void f02(float f02);

    /// Returns member 3.
    ///
    /// @return member 3
    float f03();

    /// Sets member 3.
    ///
    /// @param f03 member 3
    void f03(float f03);

    /// Returns member 4.
    ///
    /// @return member 4
    float f04();

    /// Sets member 4.
    ///
    /// @param f04 member 4
    void f04(float f04);

    /// Returns member 5.
    ///
    /// @return member 5
    float f05();

    /// Sets member 5.
    ///
    /// @param f05 member 5
    void f05(float f05);

    /// Returns member 6.
    ///
    /// @return member 6
    float f06();

    /// Sets member 6.
    ///
    /// @param f06 member 6
    void f06(float f06);

    /// Returns member 7.
    ///
    /// @return member 7
    float f07();

    /// Sets member 7.
    ///
    /// @param f07 member 7
    void f07(float f07);

    /// Returns member 8.
    ///
    /// @return member 8
    float f08();

    /// Sets member 8.
    ///
    /// @param f08 member 8
    void f08(float f08);

    /// Returns member 9.
    ///
    /// @return member 9
    float f09();

    /// Sets member 9.
    ///
    /// @param f09 member 9
    void f09(float f09);

    /// Returns member 10.
    ///
    /// @return member 10
    float f10();

    /// Sets member 10.
    ///
    /// @param f10 member 10
    void f10(float f10);

    /// Returns member 11.
    ///
    /// @return member 11
    float f11();

    /// Sets member 11.
    ///
    /// @param f11 member 11
    void f11(float f11);

    /// Returns member 12.
    ///
    /// @return member 12
    float f12();

    /// Sets member 12.
    ///
    /// @param f12 member 12
    void f12(float f12);

    /// Returns member 13.
    ///
    /// @return member 13
    float f13();

    /// Sets member 13.
    ///
    /// @param f13 member 13
    void f13(float f13);

    /// Returns member 14.
    ///
    /// @return member 14
    float f14();

    /// Sets member 14.
    ///
    /// @param f14 member 14
    void f14(float f14);

    /// Returns member 15.
    ///
    /// @return member 15
    float f15();

    /// Sets member 15.
    ///
    /// @param f15 member 15
    void f15(float f15);
}

package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.Wide;

/** The static helpers of {@code $Wide$$Component}, in the generated shape (vision §4.1, §4.3). */
final class WideColumns {
    private WideColumns() {}

    static void load(
            Wide c,
            float[] f0,
            float[] f1,
            float[] f2,
            float[] f3,
            float[] f4,
            float[] f5,
            float[] f6,
            float[] f7,
            float[] f8,
            float[] f9,
            float[] f10,
            float[] f11,
            float[] f12,
            float[] f13,
            float[] f14,
            float[] f15,
            int row) {
        c.f0 = f0[row];
        c.f1 = f1[row];
        c.f2 = f2[row];
        c.f3 = f3[row];
        c.f4 = f4[row];
        c.f5 = f5[row];
        c.f6 = f6[row];
        c.f7 = f7[row];
        c.f8 = f8[row];
        c.f9 = f9[row];
        c.f10 = f10[row];
        c.f11 = f11[row];
        c.f12 = f12[row];
        c.f13 = f13[row];
        c.f14 = f14[row];
        c.f15 = f15[row];
    }

    static void store(
            Wide c,
            float[] f0,
            float[] f1,
            float[] f2,
            float[] f3,
            float[] f4,
            float[] f5,
            float[] f6,
            float[] f7,
            float[] f8,
            float[] f9,
            float[] f10,
            float[] f11,
            float[] f12,
            float[] f13,
            float[] f14,
            float[] f15,
            int row) {
        f0[row] = c.f0;
        f1[row] = c.f1;
        f2[row] = c.f2;
        f3[row] = c.f3;
        f4[row] = c.f4;
        f5[row] = c.f5;
        f6[row] = c.f6;
        f7[row] = c.f7;
        f8[row] = c.f8;
        f9[row] = c.f9;
        f10[row] = c.f10;
        f11[row] = c.f11;
        f12[row] = c.f12;
        f13[row] = c.f13;
        f14[row] = c.f14;
        f15[row] = c.f15;
    }
}

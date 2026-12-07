package be.imgn.ecs.benchmarks.parallel;

/// A participant's field-shape view of a velocity in the hand-written baselines.
class VelocityFieldsView extends Pad {
    private float dx;
    private float dy;
    private float[] dxColumn = new float[1];
    private float[] dyColumn = new float[1];
    private int row;

    /// Creates the view; [Padded] pads it after its fields.
    VelocityFieldsView() {}

    /// Fetches the columns.
    ///
    /// @param dx the column of `dx`
    /// @param dy the column of `dy`
    final void attach(float[] dx, float[] dy) {
        dxColumn = dx;
        dyColumn = dy;
    }

    /// Loads the members of a row into the view's fields, as a generated `$C$$Impl` does.
    ///
    /// @param row the row
    final void load(int row) {
        this.row = row;
        dx = dxColumn[row];
        dy = dyColumn[row];
    }

    /// Stores the view's fields back into the row loaded last.
    final void store() {
        dxColumn[row] = dx;
        dyColumn[row] = dy;
    }

    /// Returns the loaded member `dx`.
    ///
    /// @return the member
    final float dx() {
        return dx;
    }

    /// Sets the member `dx`, stored back by [#store()].
    ///
    /// @param dx the member
    final void dx(float dx) {
        this.dx = dx;
    }

    /// Returns the loaded member `dy`.
    ///
    /// @return the member
    final float dy() {
        return dy;
    }

    /// Sets the member `dy`, stored back by [#store()].
    ///
    /// @param dy the member
    final void dy(float dy) {
        this.dy = dy;
    }

    /// The view as the baselines create it: 144 `byte` fields after its own, as the engine pads its systems.
    static final class Padded extends VelocityFieldsView {

        private byte unusedR000;
        private byte unusedR001;
        private byte unusedR002;
        private byte unusedR003;
        private byte unusedR004;
        private byte unusedR005;
        private byte unusedR006;
        private byte unusedR007;
        private byte unusedR008;
        private byte unusedR009;
        private byte unusedR010;
        private byte unusedR011;
        private byte unusedR012;
        private byte unusedR013;
        private byte unusedR014;
        private byte unusedR015;
        private byte unusedR016;
        private byte unusedR017;
        private byte unusedR018;
        private byte unusedR019;
        private byte unusedR020;
        private byte unusedR021;
        private byte unusedR022;
        private byte unusedR023;
        private byte unusedR024;
        private byte unusedR025;
        private byte unusedR026;
        private byte unusedR027;
        private byte unusedR028;
        private byte unusedR029;
        private byte unusedR030;
        private byte unusedR031;
        private byte unusedR032;
        private byte unusedR033;
        private byte unusedR034;
        private byte unusedR035;
        private byte unusedR036;
        private byte unusedR037;
        private byte unusedR038;
        private byte unusedR039;
        private byte unusedR040;
        private byte unusedR041;
        private byte unusedR042;
        private byte unusedR043;
        private byte unusedR044;
        private byte unusedR045;
        private byte unusedR046;
        private byte unusedR047;
        private byte unusedR048;
        private byte unusedR049;
        private byte unusedR050;
        private byte unusedR051;
        private byte unusedR052;
        private byte unusedR053;
        private byte unusedR054;
        private byte unusedR055;
        private byte unusedR056;
        private byte unusedR057;
        private byte unusedR058;
        private byte unusedR059;
        private byte unusedR060;
        private byte unusedR061;
        private byte unusedR062;
        private byte unusedR063;
        private byte unusedR064;
        private byte unusedR065;
        private byte unusedR066;
        private byte unusedR067;
        private byte unusedR068;
        private byte unusedR069;
        private byte unusedR070;
        private byte unusedR071;
        private byte unusedR072;
        private byte unusedR073;
        private byte unusedR074;
        private byte unusedR075;
        private byte unusedR076;
        private byte unusedR077;
        private byte unusedR078;
        private byte unusedR079;
        private byte unusedR080;
        private byte unusedR081;
        private byte unusedR082;
        private byte unusedR083;
        private byte unusedR084;
        private byte unusedR085;
        private byte unusedR086;
        private byte unusedR087;
        private byte unusedR088;
        private byte unusedR089;
        private byte unusedR090;
        private byte unusedR091;
        private byte unusedR092;
        private byte unusedR093;
        private byte unusedR094;
        private byte unusedR095;
        private byte unusedR096;
        private byte unusedR097;
        private byte unusedR098;
        private byte unusedR099;
        private byte unusedR100;
        private byte unusedR101;
        private byte unusedR102;
        private byte unusedR103;
        private byte unusedR104;
        private byte unusedR105;
        private byte unusedR106;
        private byte unusedR107;
        private byte unusedR108;
        private byte unusedR109;
        private byte unusedR110;
        private byte unusedR111;
        private byte unusedR112;
        private byte unusedR113;
        private byte unusedR114;
        private byte unusedR115;
        private byte unusedR116;
        private byte unusedR117;
        private byte unusedR118;
        private byte unusedR119;
        private byte unusedR120;
        private byte unusedR121;
        private byte unusedR122;
        private byte unusedR123;
        private byte unusedR124;
        private byte unusedR125;
        private byte unusedR126;
        private byte unusedR127;
        private byte unusedR128;
        private byte unusedR129;
        private byte unusedR130;
        private byte unusedR131;
        private byte unusedR132;
        private byte unusedR133;
        private byte unusedR134;
        private byte unusedR135;
        private byte unusedR136;
        private byte unusedR137;
        private byte unusedR138;
        private byte unusedR139;
        private byte unusedR140;
        private byte unusedR141;
        private byte unusedR142;
        private byte unusedR143;

        /// Creates the view.
        Padded() {}
    }
}

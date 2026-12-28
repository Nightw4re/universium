package com.universium.astrafabrica.machine;

/**
 * Where the parts of a machine's window lie: the fabricator has three rows of inputs, a square of outputs and a row
 * of cards, and so a taller window than the other two.
 */
public record MachineLayout(int height, int inputY, int outputColumns, int outputX, int outputY, int cardsY,
                            int textY, int inventoryY, int tankY) {
    public static final int WIDTH = 176;
    public static final int INPUT_X = 38;
    public static final int CARDS_X = 17;
    public static final int TANK_X = 8;
    public static final int OUT_TANK_X = 156;

    /** The laboratory's row of what an attempt takes and can give, shown and not to be touched. */
    public static final int NAME_Y = 18;
    public static final int NEEDS_Y = 38;
    public static final int NEEDS = 6;
    public static final int CARDS_SHOWN = 3;

    public static MachineLayout of(MachineKind kind) {
        if (kind == MachineKind.LABORATORY) {
            return new MachineLayout(222, 58, 1, 134, 67, 0, 100, 140, 58);
        }
        return kind.cards == 0 ? new MachineLayout(172, 35, 1, 134, 35, 0, 58, 90, 18)
                : new MachineLayout(224, 19, 2, 134, 28, 94, 116, 142, 18);
    }
}

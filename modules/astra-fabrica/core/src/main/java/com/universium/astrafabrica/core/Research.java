package com.universium.astrafabrica.core;

/** How an experiment of the research laboratory comes out. */
public final class Research {
    /** After so many failures in one field the next attempt is certain. */
    public static final int GUARANTEE = 3;

    private Research() {
    }

    /**
     * Which of the candidates an attempt gives, or -1 when it fails.
     *
     * @param success a roll from 0 to under 1, under the chance for a success
     * @param pick    a roll from 0 to under 1 for which candidate, by their weights
     * @param weights how likely each candidate is beside the others, all above nought
     */
    public static int draw(double chance, int failures, double success, double pick, int[] weights) {
        if (weights.length == 0 || failures < GUARANTEE && success >= chance) {
            return -1;
        }
        long whole = 0;
        for (int weight : weights) {
            whole += weight;
        }
        double at = pick * whole;
        for (int i = 0; i < weights.length; i++) {
            at -= weights[i];
            if (at < 0) {
                return i;
            }
        }
        return weights.length - 1;
    }
}

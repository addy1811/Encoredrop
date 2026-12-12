package com.encoredrop.inventory.service;

import java.util.ArrayList;
import java.util.List;

/** Decides the seat labels for a new event: rows A to Z, so any size up to 1000 seats fits. */
public final class SeatLayout {

    private static final int ROWS = 26;
    private static final int MIN_SEATS_PER_ROW = 10;

    private SeatLayout() {
    }

    /** Labels like A-1, A-2 ... in row order. Rows fill up before the next row starts. */
    public static List<String> labels(int seatCount) {
        int perRow = Math.max(MIN_SEATS_PER_ROW, (int) Math.ceil(seatCount / (double) ROWS));
        List<String> labels = new ArrayList<>(seatCount);
        for (int i = 0; i < seatCount; i++) {
            char row = (char) ('A' + i / perRow);
            labels.add(row + "-" + (i % perRow + 1));
        }
        return labels;
    }
}
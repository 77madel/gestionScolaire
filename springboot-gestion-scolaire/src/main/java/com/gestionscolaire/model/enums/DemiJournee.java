package com.gestionscolaire.model.enums;

import java.time.LocalTime;

/** Matin ou après-midi. */
public enum DemiJournee {
    MATIN, APRES_MIDI;

    private static final LocalTime MIDI = LocalTime.of(12, 30);

    public static DemiJournee de(LocalTime debut) {
        return debut.isBefore(MIDI) ? MATIN : APRES_MIDI;
    }
}

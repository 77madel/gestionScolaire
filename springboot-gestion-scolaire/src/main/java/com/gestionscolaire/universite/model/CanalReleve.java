package com.gestionscolaire.universite.model;

import java.util.List;

/** D'où vient un relevé, et les reçus auxquels il se compare. */
public enum CanalReleve {
    MOBILE(List.of(ModeVersement.MOBILE_MONEY)),
    BANQUE(List.of(ModeVersement.VIREMENT, ModeVersement.CHEQUE));

    private final List<ModeVersement> modes;

    CanalReleve(List<ModeVersement> modes) {
        this.modes = modes;
    }

    public List<ModeVersement> modes() {
        return modes;
    }

    /** Mode du reçu créé depuis une ligne du relevé. */
    public ModeVersement mode() {
        return modes.get(0);
    }
}

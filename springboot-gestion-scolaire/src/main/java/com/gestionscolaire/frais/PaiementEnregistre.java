package com.gestionscolaire.frais;

import java.util.UUID;

/** Signalé après l'enregistrement d'un paiement. aConfirmer : la famille doit recevoir un message. */
public record PaiementEnregistre(UUID eleveId, UUID etablissementId, String montant, String recu, boolean aConfirmer) {
}

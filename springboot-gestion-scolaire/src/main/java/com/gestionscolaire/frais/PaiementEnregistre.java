package com.gestionscolaire.frais;

import java.util.UUID;

/** Signalé après l'enregistrement d'un paiement d'une famille. */
record PaiementEnregistre(UUID eleveId, UUID etablissementId, String montant, String recu) {
}

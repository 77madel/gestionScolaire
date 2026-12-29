package com.gestionscolaire.frais;

import java.util.UUID;

/** Signalé après l'enregistrement d'un paiement d'une famille ; texte : ce qu'on lui écrit. */
record PaiementEnregistre(UUID eleveId, UUID etablissementId, String titre, String texte) {
}

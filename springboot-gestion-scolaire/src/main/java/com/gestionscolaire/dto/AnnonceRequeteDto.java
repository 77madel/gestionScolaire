package com.gestionscolaire.dto;

import java.util.UUID;

/**
 * Requête de diffusion d'une annonce générale par e-mail/SMS - cf. COM-01/COM-02. Portée résolue
 * à partir de classeId/niveauId : classeId seul -> CLASSE ; niveauId seul -> NIVEAU (nécessite
 * anneeScolaireId) ; aucun des deux -> ETABLISSEMENT (nécessite aussi anneeScolaireId). Les deux
 * ne peuvent jamais être renseignés ensemble.
 */
public record AnnonceRequeteDto(
        UUID classeId,
        UUID niveauId,
        UUID anneeScolaireId,
        String message
) {}

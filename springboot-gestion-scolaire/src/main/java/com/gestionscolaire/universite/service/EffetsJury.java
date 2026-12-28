package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.StatutJury;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Ce qu'un jury interdit ailleurs : changer une note jugée, annoncer un rattrapage trop tôt, passer sans son accord. */
@Component
@RequiredArgsConstructor
class EffetsJury {

    private final JuryRepository juryRepository;
    private final ProcesVerbalRepository pvRepository;
    private final LigneProcesVerbalRepository ligneRepository;

    /** Les notes d'un semestre ne changent ni pendant la délibération, ni après la signature. */
    void exigerNotesLibres(UUID anneeId, UUID formationId, int semestre) {
        for (Jury j : juryRepository.findByAnneeIdAndFormationIdAndSemestreOrderBySessionAsc(anneeId, formationId, semestre)) {
            if (j.getStatut() == StatutJury.OUVERT) {
                throw new RegleGestionException("Le jury délibère sur ce semestre : son président doit d'abord suspendre la délibération.");
            }
            if (j.getStatut() == StatutJury.SIGNE) {
                throw new RegleGestionException("Le procès-verbal de ce semestre est signé : la direction doit d'abord rouvrir la délibération.");
            }
        }
    }

    /** Les règles changent avant l'ouverture seulement (EF-JUR-04). */
    void exigerReglesLibres(UUID formationId) {
        if (juryRepository.findByFormationId(formationId).stream().anyMatch(j -> j.getStatut() == StatutJury.OUVERT)) {
            throw new RegleGestionException("Un jury délibère sur cette formation : les règles changeront après la signature de son procès-verbal.");
        }
    }

    /** Convoquer au rattrapage annonce un résultat : il doit être publié (RG-EVA-11). */
    void exigerPremiereSessionPubliee(UUID anneeId, UUID formationId, int semestre) {
        boolean publiee = juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(anneeId, formationId, semestre, 1).stream()
                .flatMap(j -> pvRepository.findByJuryIdOrderByVersionDesc(j.getId()).stream()).anyMatch(ProcesVerbal::estPublie);
        if (!publiee) {
            throw new RegleGestionException("Convoquer au rattrapage annonce un résultat : le jury de la première session doit d'abord publier les siens.");
        }
    }

    /** Une réinscription respecte la dernière décision du jury sur l'année d'études. Sans jury, rien n'est vérifié. */
    void verifierSuite(InscriptionUniversitaire derniere, boolean passage) {
        List<LigneProcesVerbal> lignes = ligneRepository.enVigueur(List.of(derniere.getEleveId())).stream().filter(l -> l.getInscriptionId().equals(derniere.getId())).toList();
        if (lignes.stream().anyMatch(l -> l.getDecision() == DecisionJury.EXCLUSION)) {
            throw new RegleGestionException("Le jury a décidé l'exclusion de cet étudiant.");
        }
        DecisionJury decision = null;
        int session = 0;
        for (LigneProcesVerbal l : lignes) {
            Jury jury = juryRepository.findById(pvRepository.findById(l.getPvId()).orElseThrow().getJuryId()).orElseThrow();
            if (jury.getSemestre() == 2 * derniere.getNiveau() && jury.getSession() > session) {
                decision = l.getDecision();
                session = jury.getSession();
            }
        }
        if (passage && (decision == DecisionJury.AJOURNE || decision == DecisionJury.RATTRAPAGE)) {
            throw new RegleGestionException("Le jury a décidé « " + decision.getLibelle() + " » : cet étudiant ne passe pas dans l'année suivante.");
        }
    }
}

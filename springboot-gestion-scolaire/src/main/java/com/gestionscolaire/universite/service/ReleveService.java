package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.Releve;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.repository.ReleveRepository;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import com.gestionscolaire.universite.web.JuryDtos.RelevesSaisieDto;
import com.gestionscolaire.universite.web.JuryDtos.VerificationDto;
import com.gestionscolaire.security.SecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Relevés de notes, tirés des procès-verbaux (EF-DIP-01, 03, 04 et 09, PR-18). */
@Service
@RequiredArgsConstructor
@Transactional
public class ReleveService {

    private final ReleveRepository releveRepository;
    private final ProcesVerbalRepository pvRepository;
    private final LigneProcesVerbalRepository ligneRepository;
    private final JuryRepository juryRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final ReferentielNotes referentielNotes;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final PlanningService planningService;
    private final JuryService juryService;
    private final SecurityService securityService;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;

    /** Adresse du site : celle que le QR code ouvre. */
    @Value("${app.frontend-url}")
    private String adresseDuSite;

    /** Un résultat à imprimer, avec le PV et la session d'où il vient. */
    record Semestre(Jury jury, ProcesVerbal pv, LignePvDto ligne) {
    }

    /** Un relevé par étudiant. Demander deux fois le même rend le même numéro. */
    public PlanningService.Document editer(RelevesSaisieDto dto) {
        ProcesVerbal pv = pvRepository.findById(dto.pvId()).orElseThrow(() -> new ResourceNotFoundException("Procès-verbal", dto.pvId()));
        securityService.verifierMemeEtablissement(pv.getEtablissementId());
        if (!pv.isEnVigueur()) {
            throw new RegleGestionException("Ce procès-verbal a été remplacé.");
        }
        if (!pv.estPublie()) {
            throw new RegleGestionException("Les résultats ne sont pas encore publiés.");
        }
        contexte.verrouiller("releves");
        Jury jury = juryService.jury(pv.getJuryId());
        Set<UUID> demandes = new HashSet<>(dto.inscriptionIds());
        List<LignePvDto> lignes = juryService.lignes(pv.getId()).stream().filter(l -> demandes.isEmpty() || demandes.contains(l.inscriptionId())).toList();
        if (lignes.isEmpty()) {
            throw new RegleGestionException("Aucun étudiant de ce procès-verbal n'est choisi.");
        }
        Map<UUID, InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(lignes.stream().map(LignePvDto::inscriptionId).toList()).stream()
                .collect(Collectors.toMap(InscriptionUniversitaire::getId, i -> i));
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions.values());
        Formation formation = structureService.formation(jury.getFormationId());
        String annee = anneeService.annee(jury.getAnneeId()).getLibelle();
        List<DocumentJury.Feuille> feuilles = new ArrayList<>();
        for (LignePvDto ligne : lignes) {
            InscriptionUniversitaire i = inscriptions.get(ligne.inscriptionId());
            List<Semestre> semestres = dto.annee() ? annee(i, jury) : List.of(new Semestre(jury, pv, ligne));
            Releve releve = releve(i, semestres);
            feuilles.add(new DocumentJury.Feuille(releve.getNumero(), releve.getCode(), adresseDuSite.replaceAll("/+$", "") + "/#/releve/" + releve.getCode(), releve.getEmisLe(),
                    eleves.get(i.getEleveId()), formation.getIntitule(), annee, i.getNiveau(), semestres));
        }
        return DocumentJury.releves(planningService.etablissement(), feuilles, (dto.annee() ? "releves-annee-" : "releves-S" + jury.getSemestre() + "-") + annee + ".pdf");
    }

    /** Les deux semestres de l'année d'études ; pour chacun, le rattrapage remplace la première session. */
    private List<Semestre> annee(InscriptionUniversitaire i, Jury origine) {
        List<LigneProcesVerbal> lignes = ligneRepository.enVigueur(List.of(i.getEleveId())).stream().filter(l -> l.getInscriptionId().equals(i.getId())).toList();
        Semestre[] retenus = new Semestre[2];
        int premier = 2 * i.getNiveau() - 1;
        for (LigneProcesVerbal l : lignes) {
            ProcesVerbal pv = pvRepository.findById(l.getPvId()).orElseThrow();
            Jury jury = juryRepository.findById(pv.getJuryId()).orElseThrow();
            int rang = jury.getSemestre() - premier;
            if (pv.estPublie() && (rang == 0 || rang == 1) && jury.getAnneeId().equals(origine.getAnneeId()) && (retenus[rang] == null || retenus[rang].jury().getSession() < jury.getSession())) {
                retenus[rang] = new Semestre(jury, pv, juryService.lire(l.getDetail(), LignePvDto.class));
            }
        }
        for (int rang = 0; rang < 2; rang++) {
            if (retenus[rang] == null) {
                Eleve e = referentielNotes.eleves(List.of(i)).get(i.getEleveId());
                throw new RegleGestionException("Les résultats du semestre " + (premier + rang) + " de " + e.getPrenom() + " " + e.getNom() + " ne sont pas encore publiés.");
            }
        }
        return List.of(retenus);
    }

    private Releve releve(InscriptionUniversitaire i, List<Semestre> semestres) {
        UUID pv = semestres.get(0).pv().getId();
        UUID pv2 = semestres.size() > 1 ? semestres.get(1).pv().getId() : null;
        return releveRepository.findByInscriptionIdIn(List.of(i.getId())).stream().filter(r -> r.getPvId().equals(pv) && Objects.equals(r.getPv2Id(), pv2)).findFirst().orElseGet(() -> {
            Releve r = releveRepository.saveAndFlush(Releve.builder().numero(contexte.numeroSuivant("RN", releveRepository::dernierNumero)).code(AccesPublic.tirerCode())
                    .inscriptionId(i.getId()).pvId(pv).pv2Id(pv2).emisLe(LocalDateTime.now()).emisParId(contexte.utilisateurId()).build());
            contexte.tracer("EDITION_RELEVE", "Releve", r.getId(), null, r.getNumero());
            return r;
        });
    }

    /** Confirme un relevé à un tiers, sans montrer aucune note (EF-DIP-04). */
    @Transactional(readOnly = true)
    public VerificationDto verifier(String code) {
        Releve releve = releveRepository.findByCode(code.trim().toUpperCase()).orElseThrow(() -> new ResourceNotFoundException("Aucun relevé ne porte ce code."));
        return accesPublic.dans(releve.getEtablissementId().toString(), () -> {
            InscriptionUniversitaire i = inscriptionRepository.findById(releve.getInscriptionId()).orElseThrow();
            Eleve e = referentielNotes.eleves(List.of(i)).get(i.getEleveId());
            ProcesVerbal pv = pvRepository.findById(releve.getPvId()).orElseThrow();
            boolean valide = pv.isEnVigueur() && (releve.getPv2Id() == null || pvRepository.findById(releve.getPv2Id()).orElseThrow().isEnVigueur());
            return new VerificationDto(valide, accesPublic.nomUniversite(), releve.getNumero(), e.getNom(), e.getPrenom(), structureService.formation(i.getFormationId()).getIntitule(),
                    anneeService.annee(i.getAnneeId()).getLibelle(), releve.getPv2Id() == null ? (Integer) juryRepository.findById(pv.getJuryId()).orElseThrow().getSemestre() : null,
                    releve.getEmisLe());
        });
    }
}

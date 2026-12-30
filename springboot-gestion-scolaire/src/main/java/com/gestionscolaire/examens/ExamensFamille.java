package com.gestionscolaire.examens;

import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Ce qu'un élève et ses parents voient de ses examens de l'année. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExamensFamille {

    private final EtablissementRepository etablissementRepository;
    private final CandidatureExamenRepository candidatureRepository;
    private final NoteExamenRepository noteRepository;
    private final ProgrammeExamen programme;
    private final CopiesExamen copies;
    private final DossiersExamen dossiers;

    public List<ExamenFamilleDto> lire(UUID eleveId) {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null) {
            return List.of();
        }
        return candidatureRepository.deLEleve(eleveId, annee.getId()).stream().filter(c -> c.getSession().getType().examen() != null || c.getSession().getPublieeLe() != null)
                .sorted(Comparator.comparing((CandidatureExamen c) -> c.getSession().getDateDebut(), Comparator.nullsLast(Comparator.naturalOrder()))).map(this::presenter).toList();
    }

    private ExamenFamilleDto presenter(CandidatureExamen c) {
        SessionExamen s = c.getSession();
        if (s.getType().examen() != null) {
            ResultatExamenNational r = dossiers.resultats(s).get(c.getEleve().getId());
            return new ExamenFamilleDto(s.getType(), s.getLibelle(), s.getDateDebut(), s.getDateFin(), c.getCentre() == null ? s.getCentre() : c.getCentre(), c.getNumeroPlace(), null, null, List.of(),
                    r == null ? null : r.getResultat(), r == null ? null : r.getMention(), null, null);
        }
        ProgrammeExamen.Etat etat = programme.etat(s.getId());
        boolean connus = s.getAnonymatLeveLe() != null;
        List<NoteExamen> notes = connus ? noteRepository.findByEpreuveSessionId(s.getId()) : List.of();
        Map<UUID, NoteExamen> siennes = notes.stream().filter(n -> n.getCandidature().getId().equals(c.getId())).collect(Collectors.toMap(n -> n.getEpreuve().getId(), n -> n));
        LigneResultatDto ligne = connus ? copies.classer(etat, notes).stream().filter(l -> l.eleveId().equals(c.getEleve().getId())).findFirst().orElse(null) : null;
        return new ExamenFamilleDto(s.getType(), s.getLibelle(), s.getDateDebut(), s.getDateFin(), null, null, c.getSalle() == null ? null : c.getSalle().getNom(), c.getPlace(),
                etat.epreuves().stream().filter(e -> e.concerne(c.getClasse())).map(e -> new EpreuveFamilleDto(e.getMatiere().getLibelle(), e.getJour(), e.getHeureDebut(), e.getHeureFin(),
                        !siennes.containsKey(e.getId()) ? null : CopiesExamen.ecrire(siennes.get(e.getId())) + (siennes.get(e.getId()).isAbsent() ? "" : " / " + e.getBareme().stripTrailingZeros().toPlainString()))).toList(),
                null, null, ligne == null ? null : ligne.moyenne(), ligne == null ? null : ligne.rang());
    }
}

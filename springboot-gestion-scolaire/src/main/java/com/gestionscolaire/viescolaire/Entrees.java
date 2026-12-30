package com.gestionscolaire.viescolaire;

import com.gestionscolaire.absences.AppelsEcoleService;
import com.gestionscolaire.dto.ControleCarteDto;
import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.CarteEleveService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Entrée des élèves avec leur carte (CRT-10). Une entrée par jour ; elle ne remplace pas l'appel, elle montre où il la contredit. */
@Service
@RequiredArgsConstructor
@Transactional
public class Entrees {

    /** Toute l'école entre en même temps : les horaires du jour ne se recalculent pas à chaque carte. */
    private static final long HORAIRES_GARDES = 120_000;

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH'h'mm");

    private record Horaires(LocalDate jour, long lusA, Map<UUID, LocalTime> premiers) {
    }

    private record Ligne(UUID eleve, String nom, LocalTime heure) {
    }

    private final JdbcClient base;
    private final CarteEleveService cartes;
    private final EleveRepository eleveRepository;
    private final AbsenceRepository absenceRepository;
    private final AppelsEcoleService appels;
    private final ElevesPresents eleves;
    private final AuteurCourant auteur;
    private final Map<UUID, Horaires> horaires = new ConcurrentHashMap<>();

    public EntreeLueDto lireCarte(String lu) {
        String code = lu.trim().replaceAll("[/?#\\s]+$", "");
        ControleCarteDto carte = cartes.controler(code.substring(Math.max(code.lastIndexOf('/'), code.lastIndexOf('=')) + 1));
        if (!carte.valide()) {
            return new EntreeLueDto(carte.eleveId(), carte.nom(), carte.prenom(), carte.photo(), carte.classe(), "Cette carte n'est plus valable : l'entrée n'est pas notée.", false, null, null, 0);
        }
        return noter(eleve(carte.eleveId()));
    }

    public EntreeLueDto sansCarte(UUID eleveId) {
        return noter(eleve(eleveId));
    }

    private EntreeLueDto noter(Eleve e) {
        if (e.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException("Cet élève a quitté l'école.");
        }
        LocalDate jour = LocalDate.now();
        boolean nouvelle = base.sql("INSERT INTO pointage_entree (eleve_id, jour, heure, fait_par_id, etablissement_id) VALUES (:eleve, :jour, :heure, :par, :ecole) ON CONFLICT (eleve_id, jour) DO NOTHING")
                .param("eleve", e.getId()).param("jour", jour).param("heure", LocalTime.now().truncatedTo(ChronoUnit.MINUTES)).param("par", auteur.id()).param("ecole", TenantContext.get()).update() > 0;
        LocalTime heure = base.sql("SELECT heure FROM pointage_entree WHERE eleve_id = ? AND jour = ?").params(e.getId(), jour).query(LocalTime.class).single();
        Inscription i = eleves.inscription(e.getId()).orElse(null);
        LocalTime premier = i == null ? null : premiersCours(jour).get(i.getClasse().getId());
        return new EntreeLueDto(e.getId(), e.getNom(), e.getPrenom(), e.getPhoto() != null && !e.getPhoto().isBlank(), i == null ? null : i.getClasse().getNom(), null, !nouvelle, heure, premier, retard(heure, premier));
    }

    public void annuler(UUID eleveId) {
        Eleve e = eleve(eleveId);
        if (base.sql("DELETE FROM pointage_entree WHERE eleve_id = ? AND jour = ? AND etablissement_id = ?").params(eleveId, LocalDate.now(), TenantContext.get()).update() > 0) {
            auteur.tracer("ENTREE_ANNULEE", "Eleve", eleveId, null, ElevesPresents.nom(e));
        }
    }

    @Transactional(readOnly = true)
    public EntreesDto duJour(LocalDate jour) {
        List<Ligne> lignes = base.sql("SELECT p.eleve_id, e.prenom || ' ' || e.nom AS nom, p.heure FROM pointage_entree p JOIN eleve e ON e.id = p.eleve_id WHERE p.etablissement_id = ? AND p.jour = ? ORDER BY p.heure DESC, nom")
                .params(TenantContext.get(), jour).query((r, n) -> new Ligne(r.getObject("eleve_id", UUID.class), r.getString("nom"), r.getObject("heure", LocalTime.class))).list();
        Map<UUID, Inscription> inscrits = eleves.parEleve();
        if (lignes.isEmpty()) {
            return new EntreesDto(List.of(), List.of(), inscrits.size());
        }
        Map<UUID, LocalTime> premiers = premiersCours(jour), entres = new HashMap<>();
        lignes.forEach(l -> entres.put(l.eleve(), l.heure()));
        List<EntreeDto> entrees = lignes.stream().map(l -> new EntreeDto(l.eleve(), l.nom(), ElevesPresents.classe(inscrits, l.eleve()), l.heure(),
                retard(l.heure(), inscrits.containsKey(l.eleve()) ? premiers.get(inscrits.get(l.eleve()).getClasse().getId()) : null))).toList();
        List<AbsentEntreDto> absents = absenceRepository.findDesEleves(TenantContext.get(), jour, jour).stream()
                .filter(a -> a.getType() == TypeAbsence.ABSENCE && entres.containsKey(a.getEleve().getId()) && (a.getCreneau() == null || !a.getCreneau().getHeureDebut().isBefore(entres.get(a.getEleve().getId()))))
                .map(a -> new AbsentEntreDto(a.getEleve().getId(), ElevesPresents.nom(a.getEleve()), ElevesPresents.classe(inscrits, a.getEleve().getId()), entres.get(a.getEleve().getId()), cours(a)))
                .sorted(Comparator.comparing(AbsentEntreDto::eleve)).toList();
        return new EntreesDto(entrees, absents, inscrits.size());
    }

    private static String cours(Absence a) {
        return a.getCreneau() != null ? a.getCreneau().getMatiere().getLibelle() + " à " + HEURE.format(a.getCreneau().getHeureDebut()) : a.getDemiJournee() == null ? "toute la journée" : switch (a.getDemiJournee()) {
            case MATIN -> "le matin";
            case APRES_MIDI -> "l'après-midi";
        };
    }

    private Map<UUID, LocalTime> premiersCours(LocalDate jour) {
        Horaires h = horaires.get(TenantContext.get());
        if (h == null || !h.jour().equals(jour) || System.currentTimeMillis() - h.lusA() > HORAIRES_GARDES) {
            h = new Horaires(jour, System.currentTimeMillis(), appels.premiersCours(jour));
            horaires.put(TenantContext.get(), h);
        }
        return h.premiers();
    }

    private static int retard(LocalTime heure, LocalTime premier) {
        return premier == null || !heure.isAfter(premier) ? 0 : (int) ChronoUnit.MINUTES.between(premier, heure);
    }

    private Eleve eleve(UUID id) {
        return eleveRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Élève", id));
    }
}

package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.DossierEnseignant;
import com.gestionscolaire.universite.model.RegleService;
import com.gestionscolaire.universite.model.ReglageVacation;
import com.gestionscolaire.universite.model.StatutEnseignant;
import com.gestionscolaire.universite.model.TauxVacation;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.repository.RegleServiceRepository;
import com.gestionscolaire.universite.repository.ReglageVacationRepository;
import com.gestionscolaire.universite.repository.TauxVacationRepository;
import com.gestionscolaire.universite.web.VacationDtos.RegleServiceDto;
import com.gestionscolaire.universite.web.VacationDtos.ReglageVacationDto;
import com.gestionscolaire.universite.web.VacationDtos.TauxDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Règles de service et prix des heures, propres à chaque université (EF-ENS-02, 07). */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageVacationService {

    private final ReglageVacationRepository reglageRepository;
    private final RegleServiceRepository regleRepository;
    private final TauxVacationRepository tauxRepository;
    private final ServiceEnseignants service;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public ReglageVacationDto lire() {
        ReglageVacation r = service.reglage();
        return new ReglageVacationDto(r.getPoidsCm(), r.getPoidsTd(), r.getPoidsTp(), r.getAlerteJours(), regles().values().stream()
                .map(s -> new RegleServiceDto(s.getStatut(), s.getHeuresDues(), s.getHeuresMax(), s.isContratExige(), s.getRetenue(), s.piecesDemandees())).toList());
    }

    /** Les états de vacation déjà établis ne changent pas. */
    public ReglageVacationDto regler(ReglageVacationDto dto) {
        String avant = lire().toString();
        if (dto.statuts().stream().map(RegleServiceDto::statut).distinct().count() < StatutEnseignant.values().length) {
            throw new RegleGestionException("Indiquez les règles des trois statuts, une fois chacun.");
        }
        ReglageVacation r = service.reglage();
        r.setPoidsCm(dto.poidsCm());
        r.setPoidsTd(dto.poidsTd());
        r.setPoidsTp(dto.poidsTp());
        r.setAlerteJours(dto.alerteJours());
        reglageRepository.save(r);
        Map<StatutEnseignant, RegleService> regles = regles();
        for (RegleServiceDto s : dto.statuts()) {
            RegleService regle = regles.get(s.statut());
            verifierHeures(s.heuresDues(), s.heuresMax());
            regle.setHeuresDues(s.heuresDues());
            regle.setHeuresMax(s.heuresMax());
            regle.setContratExige(s.contratExige());
            regle.setRetenue(s.retenue());
            regle.setPieces(s.pieces().stream().distinct().sorted().map(Enum::name).collect(Collectors.joining(",")));
        }
        regleRepository.saveAllAndFlush(regles.values());
        ReglageVacationDto apres = lire();
        contexte.tracer("REGLAGE_VACATION", "ReglageVacation", TenantContext.get(), avant, apres.toString());
        return apres;
    }

    static void verifierHeures(Integer dues, Integer max) {
        if (dues != null && max != null && max < dues) {
            throw new RegleGestionException("La charge maximale ne peut pas être inférieure au service dû.");
        }
    }

    Map<StatutEnseignant, RegleService> regles() {
        Map<StatutEnseignant, RegleService> regles = new EnumMap<>(StatutEnseignant.class);
        for (StatutEnseignant s : StatutEnseignant.values()) {
            regles.put(s, RegleService.proposee(s));
        }
        regleRepository.findByEtablissementId(TenantContext.get()).forEach(r -> regles.put(r.getStatut(), r));
        return regles;
    }

    static Integer heuresDues(DossierEnseignant dossier, RegleService regle) {
        return dossier.getHeuresDues() != null ? dossier.getHeuresDues() : regle.getHeuresDues();
    }

    static Integer heuresMax(DossierEnseignant dossier, RegleService regle) {
        return dossier.getHeuresMax() != null ? dossier.getHeuresMax() : regle.getHeuresMax();
    }

    // --- Prix des heures ---

    @Transactional(readOnly = true)
    public List<TauxDto> taux() {
        return tauxRepository.findByEtablissementIdOrderByDepuisDesc(TenantContext.get()).stream()
                .map(t -> new TauxDto(t.getId(), t.getGrade(), t.getType(), t.getMontant(), t.getDepuis())).toList();
    }

    /** Un nouveau prix s'ajoute aux anciens, qui restent valables pour les séances d'avant. */
    public List<TauxDto> ajouterTaux(TauxDto dto) {
        String grade = AdmissionService.vide(dto.grade());
        boolean existe = tauxRepository.findByEtablissementIdOrderByDepuisDesc(TenantContext.get()).stream().anyMatch(t -> t.getDepuis().equals(dto.depuis())
                && t.getType() == dto.type() && (grade == null ? t.getGrade() == null : grade.equalsIgnoreCase(t.getGrade())));
        if (existe) {
            throw new RegleGestionException("Un prix existe déjà pour ce grade et ce type à partir de cette date : retirez-le d'abord.");
        }
        TauxVacation t = tauxRepository.saveAndFlush(TauxVacation.builder().grade(grade).type(dto.type()).montant(dto.montant()).depuis(dto.depuis()).build());
        contexte.tracer("AJOUT_TAUX_VACATION", "TauxVacation", t.getId(), null, decrire(t));
        return taux();
    }

    public List<TauxDto> retirerTaux(UUID id) {
        TauxVacation t = tauxRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prix", id));
        securityService.verifierMemeEtablissement(t.getEtablissementId());
        tauxRepository.delete(t);
        tauxRepository.flush();
        contexte.tracer("RETRAIT_TAUX_VACATION", "TauxVacation", id, decrire(t), null);
        return taux();
    }

    /** Prix de chaque type d'heure ce jour-là, pour ceux qui en ont un. */
    Map<TypeGroupe, Integer> prix(String grade, LocalDate jour) {
        List<TauxVacation> taux = tauxRepository.findByEtablissementIdOrderByDepuisDesc(TenantContext.get());
        Map<TypeGroupe, Integer> prix = new EnumMap<>(TypeGroupe.class);
        for (TypeGroupe type : TypeGroupe.values()) {
            Integer montant = taux(taux, grade, type, jour);
            if (montant != null) {
                prix.put(type, montant);
            }
        }
        return prix;
    }

    /** Prix en vigueur ce jour-là : celui du grade passe avant celui du type, puis avant le prix commun. */
    static Integer taux(List<TauxVacation> taux, String grade, TypeGroupe type, LocalDate jour) {
        return taux.stream().filter(t -> !t.getDepuis().isAfter(jour) && (t.getType() == null || t.getType() == type)
                        && (t.getGrade() == null || t.getGrade().equalsIgnoreCase(grade)))
                .max(Comparator.comparingInt((TauxVacation t) -> (t.getGrade() == null ? 0 : 2) + (t.getType() == null ? 0 : 1)).thenComparing(TauxVacation::getDepuis))
                .map(TauxVacation::getMontant).orElse(null);
    }

    private static String decrire(TauxVacation t) {
        return (t.getGrade() == null ? "tous grades" : t.getGrade()) + ", " + (t.getType() == null ? "CM, TD et TP" : t.getType()) + " : "
                + VueFinance.montant(t.getMontant()) + " depuis le " + t.getDepuis();
    }
}

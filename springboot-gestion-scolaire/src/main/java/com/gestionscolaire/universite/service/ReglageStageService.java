package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ReglageStage;
import com.gestionscolaire.universite.repository.ReglageStageRepository;
import com.gestionscolaire.universite.web.StageDtos.ReglageStageDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Règles des stages et des mémoires, et texte de la convention, choisis par chaque université. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageStageService {

    private static final List<String> MOTS = List.of("universite", "entreprise", "adresse", "representant", "etudiant", "matricule", "formation", "annee", "sujet", "debut", "fin",
            "maitre", "encadreur");
    private static final Pattern MOT = Pattern.compile("\\{([^{}]*)}");

    private final ReglageStageRepository repository;
    private final ContexteUniversite contexte;

    ReglageStage reglage() {
        UUID id = TenantContext.get();
        return repository.findById(id).orElseGet(() -> ReglageStage.builder().etablissementId(id).build());
    }

    @Transactional(readOnly = true)
    public ReglageStageDto lire() {
        ReglageStage r = reglage();
        return new ReglageStageDto(r.getPlafond(), r.getRessemblance(), r.isAvisExige(), r.isCreditsExiges(), r.getCreditsManquants(), r.isFraisExiges(), r.getJuryMinimum(),
                r.getConvention(), MOTS);
    }

    public ReglageStageDto regler(ReglageStageDto dto) {
        Matcher m = MOT.matcher(dto.convention());
        while (m.find()) {
            if (!MOTS.contains(m.group(1))) {
                throw new RegleGestionException("« {" + m.group(1) + "} » est inconnu. Mots possibles : {" + String.join("}, {", MOTS) + "}.");
            }
        }
        ReglageStage r = reglage();
        String avant = decrire(r);
        r.setPlafond(dto.plafond());
        r.setRessemblance(dto.ressemblance());
        r.setAvisExige(dto.avisExige());
        r.setCreditsExiges(dto.creditsExiges());
        r.setCreditsManquants(dto.creditsManquants());
        r.setFraisExiges(dto.fraisExiges());
        r.setJuryMinimum(dto.juryMinimum());
        r.setConvention(dto.convention().trim());
        repository.saveAndFlush(r);
        contexte.tracer("REGLAGE_STAGES", "Etablissement", r.getEtablissementId(), avant, decrire(r));
        return lire();
    }

    static String remplir(String modele, Map<String, String> valeurs) {
        return MOT.matcher(modele).replaceAll(m -> Matcher.quoteReplacement(valeurs.getOrDefault(m.group(1), "")));
    }

    private static String decrire(ReglageStage r) {
        return "Plafond " + r.getPlafond() + ", ressemblance " + r.getRessemblance() + " %, avis " + (r.isAvisExige() ? "exigé" : "facultatif") + ", crédits "
                + (r.isCreditsExiges() ? "exigés, " + r.getCreditsManquants() + " tolérés" : "non exigés") + ", frais " + (r.isFraisExiges() ? "exigés" : "non exigés")
                + ", jury de " + r.getJuryMinimum() + " au moins ; convention : " + r.getConvention();
    }
}

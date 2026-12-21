package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.EffectifClasseDto;
import com.gestionscolaire.dto.EffectifNiveauDto;
import com.gestionscolaire.dto.TableauBordDto;
import com.gestionscolaire.excel.TableauBordExcelGenerator;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.pdf.TableauBordPdfGenerator;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.StatistiqueService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Construit le tableau de bord de direction (effectifs par classe/niveau, taux d'absentéisme,
 * taux de réussite) sur l'année scolaire active - cf. STA-01. Les agrégats sont calculés à la
 * demande (pas de table de stats matérialisée) : le volume de données d'un établissement scolaire
 * reste modeste, cohérent avec l'approche déjà utilisée pour les récapitulatifs d'assiduité (cf. ABS-07).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatistiqueServiceImpl implements StatistiqueService {

    private final EtablissementRepository etablissementRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final CreneauEdtRepository creneauEdtRepository;
    private final AbsenceRepository absenceRepository;
    private final DecisionFinAnneeRepository decisionFinAnneeRepository;

    @Override
    public TableauBordDto genererTableauBord() {
        Etablissement etablissement = etablissementRequis();
        AnneeScolaire anneeActive = etablissement.getAnneeScolaireActive();
        if (anneeActive == null) {
            throw new RegleGestionException("Aucune année scolaire active n'est configurée.");
        }
        UUID anneeId = anneeActive.getId();

        List<Classe> classes = classeRepository.findByAnneeScolaireId(anneeId);

        List<EffectifClasseDto> effectifsParClasse = new ArrayList<>();
        Map<UUID, String> libelleParNiveau = new LinkedHashMap<>();
        Map<UUID, Long> effectifParNiveau = new LinkedHashMap<>();
        long effectifTotal = 0;
        long totalCreneauxPonderes = 0;

        for (Classe classe : classes) {
            // Exclut les élèves marqués sortis : sinon un élève sorti en cours d'année reste compté
            // indéfiniment dans l'effectif (son dossier d'inscription reste VALIDE) - cf. SOR-03.
            long effectifClasse = inscriptionRepository.countByClasseIdAndStatutAndEleveStatutScolariteNot(
                    classe.getId(), StatutDossier.VALIDE, StatutScolarite.SORTI);
            effectifTotal += effectifClasse;

            Niveau niveau = classe.getNiveau();
            libelleParNiveau.putIfAbsent(niveau.getId(), niveau.getLibelle());
            effectifParNiveau.merge(niveau.getId(), effectifClasse, Long::sum);

            effectifsParClasse.add(new EffectifClasseDto(classe.getId(), classe.getNom(), niveau.getLibelle(),
                    effectifClasse, classe.getEffectifMax()));

            // Approximation du volume de cours de la classe (cf. ABS-07, même convention que le
            // récapitulatif d'assiduité) : nombre de créneaux hebdomadaires x effectif.
            // Créneaux programmés depuis le début de l'année (et non ceux d'une seule semaine).
            long creneauxAnnee = com.gestionscolaire.regles.CreneauxSurPlage.compter(
                    creneauEdtRepository.findByClasseIdAndAnneeScolaireId(classe.getId(), anneeId),
                    anneeActive.getDateDebut(), com.gestionscolaire.regles.CreneauxSurPlage.finEffective(anneeActive.getDateFin()));
            totalCreneauxPonderes += effectifClasse * creneauxAnnee;
        }

        List<EffectifNiveauDto> effectifsParNiveau = effectifParNiveau.entrySet().stream()
                .map(e -> new EffectifNiveauDto(e.getKey(), libelleParNiveau.get(e.getKey()), e.getValue()))
                .toList();

        long absencesNonJustifiees = absenceRepository.countAbsencesNonJustifieesAnnee(anneeId);
        double tauxAbsenteisme = arrondir(totalCreneauxPonderes > 0
                ? 100.0 * absencesNonJustifiees / totalCreneauxPonderes
                : 0.0);

        long passages = decisionFinAnneeRepository.countByAnneeScolaireIdAndStatutAndTypeDecision(
                anneeId, StatutDecision.VALIDEE, TypeDecision.PASSAGE);
        long redoublements = decisionFinAnneeRepository.countByAnneeScolaireIdAndStatutAndTypeDecision(
                anneeId, StatutDecision.VALIDEE, TypeDecision.REDOUBLEMENT);
        long totalDecisionsValidees = passages + redoublements;
        double tauxReussite = arrondir(totalDecisionsValidees > 0
                ? 100.0 * passages / totalDecisionsValidees
                : 0.0);

        return new TableauBordDto(effectifTotal, effectifsParClasse, effectifsParNiveau,
                tauxAbsenteisme, tauxReussite, absencesNonJustifiees, totalDecisionsValidees);
    }

    @Override
    public byte[] genererTableauBordPdf() {
        Etablissement etablissement = etablissementRequis();
        TableauBordDto donnees = genererTableauBord();
        String anneeLibelle = etablissement.getAnneeScolaireActive().getLibelle();
        return TableauBordPdfGenerator.generer(donnees, etablissement, anneeLibelle);
    }

    @Override
    public byte[] genererTableauBordExcel() {
        Etablissement etablissement = etablissementRequis();
        TableauBordDto donnees = genererTableauBord();
        String anneeLibelle = etablissement.getAnneeScolaireActive().getLibelle();
        return TableauBordExcelGenerator.generer(donnees, anneeLibelle);
    }

    private Etablissement etablissementRequis() {
        UUID etablissementId = TenantContext.get();
        if (etablissementId == null) {
            throw new RegleGestionException("Aucun établissement courant dans le contexte de la requête.");
        }
        return etablissementRepository.findById(etablissementId)
                .orElseThrow(() -> new RegleGestionException("Aucun établissement configuré."));
    }

    private double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}

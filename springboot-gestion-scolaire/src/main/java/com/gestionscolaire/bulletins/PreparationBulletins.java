package com.gestionscolaire.bulletins;

import com.gestionscolaire.bulletins.AssiduiteBulletins.Assiduite;
import com.gestionscolaire.bulletins.ResultatEleve.Matiere;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.regles.Moyennes;
import com.gestionscolaire.regles.ReglesCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Écrit les bulletins calculés, sans perdre les appréciations déjà données et sans jamais toucher à un bulletin publié (règle 13). */
@Component
@RequiredArgsConstructor
class PreparationBulletins {

    private final CalculBulletins calcul;
    private final AssiduiteBulletins assiduite;
    private final BulletinRepository repository;
    private final BulletinMatiereRepository ligneRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final DecisionFinAnneeRepository decisionRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final ReglesCycleResolver reglesCycle;

    /** seulement : vide pour toute la classe. manquants : ne crée que ceux qui n'existent pas encore. Rend les bulletins écrits. */
    List<Bulletin> preparer(Classe classe, Periode periode, Collection<UUID> seulement, boolean manquants) {
        repository.verrouiller(classe.getId() + "/" + periode.getId());
        List<ResultatEleve> resultats = calcul.calculer(classe, periode);
        Map<UUID, Bulletin> derniers = derniers(resultats.stream().map(r -> r.inscription().getEleve().getId()).toList(), periode.getId());
        List<ResultatEleve> aEcrire = resultats.stream().filter(r -> {
            UUID eleve = r.inscription().getEleve().getId();
            Bulletin b = derniers.get(eleve);
            return (seulement.isEmpty() || seulement.contains(eleve)) && (b == null || !manquants && b.getStatut() != StatutBulletin.PUBLIE);
        }).toList();
        if (!manquants && seulement.isEmpty()) {
            retirerLesPartis(classe, periode, resultats);
        }
        if (aEcrire.isEmpty()) {
            return List.of();
        }
        Contexte contexte = contexte(classe, periode, resultats, aEcrire.stream().map(r -> r.inscription().getEleve().getId()).toList());
        List<Bulletin> ecrits = new ArrayList<>();
        for (ResultatEleve r : aEcrire) {
            Bulletin b = derniers.get(r.inscription().getEleve().getId());
            ecrits.add(repository.save(remplir(b != null ? b : Bulletin.builder().eleve(r.inscription().getEleve()).periode(periode).version(1).build(), r, classe, contexte)));
        }
        Map<UUID, List<BulletinMatiere>> lignes = ligneRepository.findByBulletinIdIn(ecrits.stream().map(Bulletin::getId).toList()).stream().collect(Collectors.groupingBy(l -> l.getBulletin().getId()));
        for (int i = 0; i < ecrits.size(); i++) {
            ecrireLignes(ecrits.get(i), aEcrire.get(i).matieres(), lignes.getOrDefault(ecrits.get(i).getId(), List.of()), contexte.enseignants());
        }
        return ecrits;
    }

    Map<UUID, Bulletin> derniers(List<UUID> eleves, UUID periode) {
        return eleves.isEmpty() ? Map.of() : repository.dernieresVersions(eleves, periode).stream().collect(Collectors.toMap(b -> b.getEleve().getId(), b -> b, (a, b) -> a));
    }

    /** Un brouillon resté dans la classe d'un élève parti ou changé de classe. */
    private void retirerLesPartis(Classe classe, Periode periode, List<ResultatEleve> resultats) {
        Set<UUID> presents = resultats.stream().map(r -> r.inscription().getEleve().getId()).collect(Collectors.toSet());
        repository.deLaClasse(classe.getId(), periode.getId(), TenantContext.get()).stream()
                .filter(b -> !presents.contains(b.getEleve().getId()) && (b.getStatut() == StatutBulletin.BROUILLON || b.getStatut() == StatutBulletin.CONTROLE)).forEach(repository::delete);
    }

    private record Contexte(Etablissement ecole, ReglageBulletin reglage, ReglesCycle regles, Map<UUID, Assiduite> assiduite, Map<UUID, String> enseignants, Map<UUID, List<BigDecimal>> autresPeriodes,
                            List<BigDecimal> classees) {
    }

    private Contexte contexte(Classe classe, Periode periode, List<ResultatEleve> tous, List<UUID> eleves) {
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        Map<UUID, String> enseignants = affectationRepository.findByClasseIdAndAnneeScolaireId(classe.getId(), classe.getAnneeScolaire().getId()).stream()
                .collect(Collectors.toMap(a -> a.getMatiere().getId(), a -> a.getEnseignant().getPrenom() + " " + a.getEnseignant().getNom(), (a, b) -> a.equals(b) ? a : a + ", " + b));
        Map<UUID, List<BigDecimal>> autres = !periode.isPeriodeFinale() ? Map.of() : repository.dernieresDeLAnnee(eleves, periode.getAnneeScolaire().getId()).stream()
                .filter(b -> !b.getPeriode().getId().equals(periode.getId()) && b.getMoyenneGenerale() != null)
                .collect(Collectors.groupingBy(b -> b.getEleve().getId(), Collectors.mapping(Bulletin::getMoyenneGenerale, Collectors.toList())));
        return new Contexte(ecole, reglageRepository.de(ecole.getId()), reglesCycle.pour(classe), assiduite.calculer(classe, periode, eleves), enseignants, autres,
                tous.stream().filter(r -> r.rang() != null).map(ResultatEleve::moyenne).toList());
    }

    private Bulletin remplir(Bulletin b, ResultatEleve r, Classe classe, Contexte c) {
        Assiduite a = c.assiduite().get(r.inscription().getEleve().getId());
        int decimales = c.ecole().getBulletinDecimalesMoyenne();
        b.setClasse(classe);
        b.setStatut(StatutBulletin.BROUILLON);
        b.setDateGeneration(LocalDateTime.now());
        b.setMoyenneGenerale(r.moyenne());
        b.setTotalPoints(r.totalPoints().setScale(4, RoundingMode.HALF_UP));
        b.setTotalCoefficients(r.totalCoefficients());
        b.setRang(r.rang());
        b.setExAequo(r.exAequo());
        b.setEffectifClasse(c.classees().size());
        b.setMoyenneClasse(moyenne(c.classees(), decimales));
        b.setMoyenneMax(c.classees().stream().max(Comparator.naturalOrder()).orElse(null));
        b.setMoyenneMin(c.classees().stream().min(Comparator.naturalOrder()).orElse(null));
        b.setNoteConduite(r.conduite());
        b.setTauxAssiduite(a.taux());
        b.setHeuresAbsence(a.heures());
        b.setNombreRetards(a.retards());
        List<BigDecimal> autres = c.autresPeriodes().getOrDefault(r.inscription().getEleve().getId(), List.of());
        b.setMoyenneAnnuelle(r.moyenne() == null || autres.isEmpty() ? null : moyenne(Stream.concat(autres.stream(), Stream.of(r.moyenne())).toList(), decimales));
        if (!b.isMentionChoisie()) {
            b.setDecisionConseil(mention(r.moyenne(), c.ecole(), c.reglage(), c.regles()));
        }
        b.setDecisionConseilFinale(b.getPeriode().isPeriodeFinale() ? decision(b.getEleve().getId(), classe) : null);
        return b;
    }

    static BigDecimal moyenne(List<BigDecimal> valeurs, int decimales) {
        return valeurs.isEmpty() ? null : valeurs.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(valeurs.size()), decimales, RoundingMode.HALF_UP);
    }

    String mention(BigDecimal moyenne, Classe classe) {
        return mention(moyenne, etablissementRepository.findById(TenantContext.get()).orElseThrow(), reglageRepository.de(TenantContext.get()), reglesCycle.pour(classe));
    }

    /** La plus haute des mentions dont le seuil est atteint. Un seuil vide : l'école ne s'en sert pas. Les seuils sont réglés sur 20. */
    private static String mention(BigDecimal moyenne, Etablissement ecole, ReglageBulletin reglage, ReglesCycle regles) {
        if (moyenne == null) {
            return null;
        }
        Map<String, BigDecimal> seuils = new LinkedHashMap<>();
        seuils.put("Félicitations", ecole.getBulletinSeuilFelicitations());
        seuils.put("Tableau d'honneur", reglage.getSeuilTableauHonneur());
        seuils.put("Encouragements", ecole.getBulletinSeuilEncouragements());
        String mention = seuils.entrySet().stream().filter(s -> s.getValue() != null && moyenne.compareTo(regles.depuisParametrage(s.getValue())) >= 0)
                .max(Comparator.comparing((Map.Entry<String, BigDecimal> s) -> s.getValue())).map(Map.Entry::getKey).orElse(null);
        BigDecimal avertissement = regles.depuisParametrage(ecole.getBulletinSeuilAvertissement());
        return mention == null && avertissement != null && moyenne.compareTo(avertissement) < 0 ? "Avertissement" : mention;
    }

    /** Seulement une décision validée par la direction. */
    private String decision(UUID eleve, Classe classe) {
        return decisionRepository.findByEleveIdAndAnneeScolaireId(eleve, classe.getAnneeScolaire().getId()).filter(d -> d.getStatut() == StatutDecision.VALIDEE).map(d -> {
            String niveau = d.getNiveauValide() == null ? "" : " (" + d.getNiveauValide().getLibelle() + ")";
            return switch (d.getTypeDecision()) {
                case PASSAGE -> "Passage en classe supérieure" + niveau;
                case REDOUBLEMENT -> "Redoublement" + niveau;
                case REORIENTATION -> "Réorientation" + (d.getFiliereValidee() == null ? niveau : " (" + d.getFiliereValidee().getLibelle() + ")");
                case EXCLUSION -> "Exclusion";
                case SORTIE -> "Sortie de l'établissement";
            };
        }).orElse(null);
    }

    private void ecrireLignes(Bulletin b, List<Matiere> matieres, List<BulletinMatiere> anciennes, Map<UUID, String> enseignants) {
        Map<UUID, BulletinMatiere> parMatiere = anciennes.stream().collect(Collectors.toMap(l -> l.getMatiere().getId(), l -> l, (x, y) -> x));
        for (Matiere m : matieres) {
            com.gestionscolaire.model.Matiere matiere = m.programme().getMatiere();
            BulletinMatiere l = parMatiere.remove(matiere.getId());
            if (l == null) {
                l = BulletinMatiere.builder().bulletin(b).matiere(matiere).build();
            }
            Moyennes.Parties n = m.notes();
            l.setNoteClasse(n.classe());
            l.setNoteComposition(n.composition());
            l.setMoyenneMatiere(n.moyenne());
            l.setTotalPoints(m.points() == null ? null : m.points().setScale(4, RoundingMode.HALF_UP));
            l.setCoefficient(m.programme().getCoefficient());
            l.setRang(m.rang());
            l.setEnseignant(enseignants.get(matiere.getId()));
            ligneRepository.save(l);
        }
        ligneRepository.deleteAll(parMatiere.values());
    }
}

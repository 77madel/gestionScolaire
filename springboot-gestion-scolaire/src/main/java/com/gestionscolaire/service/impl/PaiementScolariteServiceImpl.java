package com.gestionscolaire.service.impl;

import com.gestionscolaire.model.Utilisateur;
import java.time.LocalDateTime;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementEleveDto;
import com.gestionscolaire.dto.SommeParAnneeDto;
import com.gestionscolaire.dto.SommeParTypeDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.EcheanceScolarite;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.GrilleTarifaire;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EcheanceScolariteRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.GrilleTarifaireRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.PaiementScolariteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class PaiementScolariteServiceImpl implements PaiementScolariteService {

    private final PaiementScolariteRepository paiementScolariteRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final ClasseRepository classeRepository;
    private final GrilleTarifaireRepository grilleTarifaireRepository;
    private final EcheanceScolariteRepository echeanceScolariteRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final SecurityService securityService;

    @Override
    public PaiementScolarite enregistrerPaiement(PaiementScolarite paiement) {
        securityService.verifierMemeEtablissement(paiement.getEleve().getEtablissementId());
        securityService.verifierMemeEtablissement(paiement.getAnneeScolaire().getEtablissementId());
        verifierReliquat(paiement);
        if (paiement.getNumeroRecu() == null || paiement.getNumeroRecu().isBlank()) {
            paiement.setNumeroRecu(genererNumeroRecu());
        }
        return paiementScolariteRepository.save(paiement);
    }

    /**
     * Un nouveau paiement ne peut pas dépasser ce qui reste dû pour son type (frais d'inscription
     * ou scolarité) : refusé si ce montant est déjà soldé, refusé aussi s'il dépasse le reliquat.
     * Sans grille tarifaire configurée pour la classe/le niveau de l'élève, le montant dû est
     * inconnu : aucun plafond n'est alors appliqué.
     */
    private void verifierReliquat(PaiementScolarite paiement) {
        if (paiement.getType() == null || paiement.getMontant() == null) {
            return;
        }
        UUID eleveId = paiement.getEleve().getId();
        UUID anneeScolaireId = paiement.getAnneeScolaire().getId();
        Classe classe = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId)
                .map(Inscription::getClasse)
                .orElse(null);
        if (classe == null) {
            return;
        }
        GrilleTarifaire grille = resoudreTarif(classe.getId(), classe.getNiveau().getId(), anneeScolaireId).grille();
        if (grille == null) {
            return;
        }

        boolean inscription = paiement.getType() == TypePaiement.FRAIS_INSCRIPTION;
        BigDecimal du = inscription ? grille.getMontantFraisInscription() : grille.getMontantScolariteAnnuelle();
        if (du == null) {
            return;
        }
        BigDecimal dejaPaye = sommerParType(paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId),
                paiement.getType());
        BigDecimal reliquat = du.subtract(dejaPaye).max(BigDecimal.ZERO);
        String objet = inscription ? "les frais d'inscription" : "la scolarité";

        if (reliquat.signum() == 0) {
            String deja = inscription
                    ? "Les frais d'inscription de cet élève sont déjà entièrement payés"
                    : "La scolarité de cet élève est déjà entièrement payée";
            throw new RegleGestionException(deja + " pour cette année (" + formater(dejaPaye) + " FCFA sur "
                    + formater(du) + " FCFA) : aucun nouveau paiement n'est possible.");
        }
        if (paiement.getMontant().compareTo(reliquat) > 0) {
            throw new RegleGestionException("Le montant saisi (" + formater(paiement.getMontant())
                    + " FCFA) dépasse le reste à payer pour " + objet + " : " + formater(reliquat) + " FCFA.");
        }
    }

    private static String formater(BigDecimal montant) {
        return montant.stripTrailingZeros().toPlainString();
    }

    /** Numéro de reçu attribué par le serveur, jamais fourni par le client - cf. PaiementScolariteController. */
    private String genererNumeroRecu() {
        UUID etablissementId = TenantContext.get();
        String annee = String.valueOf(Year.now().getValue());
        long sequence;
        String candidat;
        do {
            sequence = paiementScolariteRepository.countByEtablissementIdIncludingDeleted(etablissementId) + 1;
            candidat = "RECU-" + annee + "-" + String.format("%04d", sequence);
        } while (paiementScolariteRepository.existsByNumeroRecuAndEtablissementIdIncludingDeleted(candidat, etablissementId));
        return candidat;
    }

    @Override
    @Transactional(readOnly = true)
    public PaiementScolarite findById(UUID id) {
        PaiementScolarite paiement = paiementScolariteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement scolarité", id));
        securityService.verifierMemeEtablissement(paiement.getEtablissementId());
        return paiement;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaiementScolarite> findByEleveEtAnnee(UUID eleveId, UUID anneeScolaireId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        return paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId);
    }

    @Override
    public PaiementScolarite demanderAnnulation(UUID id, String motif, Utilisateur demandeur) {
        PaiementScolarite paiement = findById(id);
        if (paiement.estAnnule()) {
            throw new RegleGestionException("Ce paiement est déjà annulé.");
        }
        if (paiement.getAnnulationDemandeeLe() != null) {
            throw new RegleGestionException("L'annulation de ce paiement est déjà demandée : elle attend la réponse de la direction.");
        }
        paiement.setAnnulationMotif(motif.trim());
        paiement.setAnnulationDemandeePar(demandeur);
        paiement.setAnnulationDemandeeLe(LocalDateTime.now());
        return paiementScolariteRepository.save(paiement);
    }

    @Override
    public PaiementScolarite accepterAnnulation(UUID id, Utilisateur administrateur) {
        PaiementScolarite paiement = demandeEnAttente(id);
        // Sans encaisseur connu (paiement ancien), c'est la personne qui demande qui ne peut pas accepter.
        Utilisateur exclu = paiement.getEncaissePar() != null ? paiement.getEncaissePar() : paiement.getAnnulationDemandeePar();
        if (administrateur == null || exclu != null && exclu.getId().equals(administrateur.getId())) {
            throw new RegleGestionException(paiement.getEncaissePar() != null
                    ? "Vous avez encaissé ce paiement : une autre personne de la direction doit accepter son annulation."
                    : "Vous avez demandé cette annulation : une autre personne de la direction doit l'accepter.");
        }
        paiement.setAnnulePar(administrateur);
        paiement.setAnnuleLe(LocalDateTime.now());
        return paiementScolariteRepository.save(paiement);
    }

    @Override
    public PaiementScolarite refuserAnnulation(UUID id) {
        PaiementScolarite paiement = demandeEnAttente(id);
        paiement.setAnnulationMotif(null);
        paiement.setAnnulationDemandeePar(null);
        paiement.setAnnulationDemandeeLe(null);
        return paiementScolariteRepository.save(paiement);
    }

    private PaiementScolarite demandeEnAttente(UUID id) {
        PaiementScolarite paiement = findById(id);
        if (paiement.estAnnule() || paiement.getAnnulationDemandeeLe() == null) {
            throw new RegleGestionException("Aucune annulation n'est en attente pour ce paiement.");
        }
        return paiement;
    }

    @Override
    @Transactional(readOnly = true)
    public SituationPaiementDto situation(UUID eleveId, UUID anneeScolaireId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());

        Classe classe = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId)
                .map(Inscription::getClasse)
                .orElse(null);
        TarifResolu tarif = classe != null
                ? resoudreTarif(classe.getId(), classe.getNiveau().getId(), anneeScolaireId)
                : new TarifResolu(null, List.of());

        List<PaiementScolarite> paiements = paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleveId, anneeScolaireId);
        return construireSituation(eleveId, anneeScolaireId, paiements, tarif.grille(), tarif.echeances());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SituationPaiementEleveDto> situationParClasse(UUID classeId, UUID anneeScolaireId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        securityService.verifierMemeEtablissement(classe.getEtablissementId());

        TarifResolu tarif = resoudreTarif(classeId, classe.getNiveau().getId(), anneeScolaireId);

        return inscriptionRepository.findByClasseIdAndStatutAndEtablissementId(classeId, StatutDossier.VALIDE, TenantContext.get())
                .stream()
                .map(inscription -> {
                    Eleve eleve = inscription.getEleve();
                    List<PaiementScolarite> paiements = paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId);
                    SituationPaiementDto situation = construireSituation(eleve.getId(), anneeScolaireId, paiements, tarif.grille(), tarif.echeances());
                    return new SituationPaiementEleveDto(eleve.getId(), eleve.getNom(), eleve.getPrenom(), eleve.getMatricule(),
                            classe.getNom(), situation.montantDuTotal(), situation.montantPayeTotal(), situation.resteAPayer(), situation.enRetard());
                })
                .sorted(Comparator.comparing(SituationPaiementEleveDto::eleveNom).thenComparing(SituationPaiementEleveDto::elevePrenom))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SituationPaiementEleveDto> alertesPaiement(UUID anneeScolaireId) {
        List<Inscription> inscriptions = inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE);
        if (inscriptions.isEmpty()) {
            return List.of();
        }
        securityService.verifierMemeEtablissement(inscriptions.get(0).getEtablissementId());

        // Regroupées par classe (pas par niveau) : une surcharge de tarif peut différer d'une classe à l'autre.
        Map<UUID, List<Inscription>> parClasse = inscriptions.stream()
                .collect(Collectors.groupingBy(inscription -> inscription.getClasse().getId()));

        List<SituationPaiementEleveDto> alertes = new ArrayList<>();
        for (List<Inscription> inscriptionsDeLaClasse : parClasse.values()) {
            Classe classe = inscriptionsDeLaClasse.get(0).getClasse();
            TarifResolu tarif = resoudreTarif(classe.getId(), classe.getNiveau().getId(), anneeScolaireId);

            for (Inscription inscription : inscriptionsDeLaClasse) {
                Eleve eleve = inscription.getEleve();
                List<PaiementScolarite> paiements = paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId);
                SituationPaiementDto situation = construireSituation(eleve.getId(), anneeScolaireId, paiements, tarif.grille(), tarif.echeances());
                // Alerte uniquement si un montant reste dû (couvre à la fois "en retard" et "pas encore soldé").
                if (situation.resteAPayer().signum() > 0) {
                    alertes.add(new SituationPaiementEleveDto(eleve.getId(), eleve.getNom(), eleve.getPrenom(), eleve.getMatricule(),
                            classe.getNom(), situation.montantDuTotal(), situation.montantPayeTotal(),
                            situation.resteAPayer(), situation.enRetard()));
                }
            }
        }

        return alertes.stream()
                .sorted(Comparator.comparing(SituationPaiementEleveDto::enRetard).reversed()
                        .thenComparing(SituationPaiementEleveDto::eleveNom))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StatistiqueFinanciereDto statistiquesFinancieres(UUID anneeScolaireId) {
        AnneeScolaire annee = anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId));
        securityService.verifierMemeEtablissement(annee.getEtablissementId());
        UUID etablissementId = annee.getEtablissementId();

        List<SommeParTypeDto> sommesParType = paiementScolariteRepository.sommerParType(anneeScolaireId, etablissementId);
        BigDecimal totalInscription = sommesParType.stream()
                .filter(s -> s.type() == TypePaiement.FRAIS_INSCRIPTION).map(SommeParTypeDto::total).findFirst().orElse(BigDecimal.ZERO);
        BigDecimal totalScolarite = sommesParType.stream()
                .filter(s -> s.type() == TypePaiement.TRANCHE_SCOLARITE).map(SommeParTypeDto::total).findFirst().orElse(BigDecimal.ZERO);
        BigDecimal totalRecette = totalInscription.add(totalScolarite);

        // Montant total attendu, tous élèves inscrits confondus, et détail par niveau - même
        // résolution classe > niveau que pour alertesPaiement().
        List<Inscription> inscriptions = inscriptionRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDossier.VALIDE);
        Map<UUID, List<Inscription>> parClasse = inscriptions.stream()
                .collect(Collectors.groupingBy(inscription -> inscription.getClasse().getId()));

        BigDecimal totalDu = BigDecimal.ZERO;
        Map<String, BigDecimal[]> cumulsParNiveau = new LinkedHashMap<>();
        for (List<Inscription> inscriptionsDeLaClasse : parClasse.values()) {
            Classe classe = inscriptionsDeLaClasse.get(0).getClasse();
            TarifResolu tarif = resoudreTarif(classe.getId(), classe.getNiveau().getId(), anneeScolaireId);
            String niveauLibelle = classe.getNiveau().getLibelle();
            BigDecimal[] cumuls = cumulsParNiveau.computeIfAbsent(niveauLibelle, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});

            for (Inscription inscription : inscriptionsDeLaClasse) {
                Eleve eleve = inscription.getEleve();
                List<PaiementScolarite> paiements = paiementScolariteRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId);
                SituationPaiementDto situation = construireSituation(eleve.getId(), anneeScolaireId, paiements, tarif.grille(), tarif.echeances());
                totalDu = totalDu.add(situation.montantDuTotal());
                cumuls[0] = cumuls[0].add(situation.montantDuTotal());
                cumuls[1] = cumuls[1].add(situation.montantPayeTotal());
            }
        }

        BigDecimal resteAPercevoir = totalDu.subtract(totalRecette).max(BigDecimal.ZERO);
        int pourcentageRecouvrement = totalDu.signum() > 0
                ? totalRecette.multiply(BigDecimal.valueOf(100)).divide(totalDu, 0, RoundingMode.HALF_UP).intValue()
                : 0;

        List<StatistiqueFinanciereDto.RecetteNiveauDto> recettesParNiveau = cumulsParNiveau.entrySet().stream()
                .map(e -> new StatistiqueFinanciereDto.RecetteNiveauDto(e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[0].subtract(e.getValue()[1]).max(BigDecimal.ZERO)))
                .sorted(Comparator.comparing(StatistiqueFinanciereDto.RecetteNiveauDto::niveauLibelle))
                .toList();

        // Comparaison avec les années précédentes : total brut reçu par année (indépendant de la
        // grille tarifaire, qui peut ne pas être configurée pour les années archivées).
        List<SommeParAnneeDto> sommesParAnnee = paiementScolariteRepository.sommerParAnnee(etablissementId);
        Map<UUID, BigDecimal> totalParAnneeId = sommesParAnnee.stream()
                .collect(Collectors.toMap(SommeParAnneeDto::anneeScolaireId, SommeParAnneeDto::total));
        List<StatistiqueFinanciereDto.RecetteAnneeDto> historiqueAnnees = anneeScolaireRepository.findByEtablissementId(etablissementId).stream()
                .sorted(Comparator.comparing(AnneeScolaire::getDateDebut))
                .map(a -> new StatistiqueFinanciereDto.RecetteAnneeDto(a.getLibelle(), totalParAnneeId.getOrDefault(a.getId(), BigDecimal.ZERO)))
                .toList();

        return new StatistiqueFinanciereDto(anneeScolaireId, annee.getLibelle(), totalInscription, totalScolarite, totalRecette,
                totalDu, resteAPercevoir, pourcentageRecouvrement, recettesParNiveau, historiqueAnnees);
    }

    private record TarifResolu(GrilleTarifaire grille, List<EcheanceScolarite> echeances) {}

    /**
     * Cherche d'abord un tarif/échéancier propre à cette classe précise ; à défaut, retombe sur
     * celui du niveau entier - cf. signalement "les montants ne sont pas forcément les mêmes
     * selon les classes". Un échéancier de classe remplace entièrement celui du niveau (pas de fusion).
     */
    private TarifResolu resoudreTarif(UUID classeId, UUID niveauId, UUID anneeScolaireId) {
        GrilleTarifaire grille = grilleTarifaireRepository.findByClasseIdAndAnneeScolaireId(classeId, anneeScolaireId)
                .or(() -> grilleTarifaireRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNull(niveauId, anneeScolaireId))
                .orElse(null);

        List<EcheanceScolarite> echeancesClasse = echeanceScolariteRepository.findByClasseIdAndAnneeScolaireIdOrderByDateEcheanceAsc(classeId, anneeScolaireId);
        List<EcheanceScolarite> echeances = !echeancesClasse.isEmpty()
                ? echeancesClasse
                : echeanceScolariteRepository.findByNiveauIdAndAnneeScolaireIdAndClasseIsNullOrderByDateEcheanceAsc(niveauId, anneeScolaireId);

        return new TarifResolu(grille, echeances);
    }

    /**
     * Relie les différents types de paiement à un même montant dû (cf. GrilleTarifaire) et juge un
     * éventuel retard par échéance dépassée non couverte (cf. EcheanceScolarite) plutôt que par un
     * seuil global en % qui pénalisait injustement en début d'année.
     */
    private SituationPaiementDto construireSituation(UUID eleveId, UUID anneeScolaireId, List<PaiementScolarite> paiements,
                                                       GrilleTarifaire grille, List<EcheanceScolarite> echeancesNiveau) {
        BigDecimal payeInscription = sommerParType(paiements, TypePaiement.FRAIS_INSCRIPTION);
        BigDecimal payeScolarite = sommerParType(paiements, TypePaiement.TRANCHE_SCOLARITE);

        BigDecimal duInscription = grille != null ? grille.getMontantFraisInscription() : BigDecimal.ZERO;
        BigDecimal duScolarite = grille != null ? grille.getMontantScolariteAnnuelle() : BigDecimal.ZERO;
        BigDecimal duTotal = duInscription.add(duScolarite);
        BigDecimal payeTotal = payeInscription.add(payeScolarite);
        BigDecimal reste = duTotal.subtract(payeTotal).max(BigDecimal.ZERO);

        int pourcentage = duTotal.signum() > 0
                ? payeTotal.multiply(BigDecimal.valueOf(100)).divide(duTotal, 0, RoundingMode.HALF_UP).intValue()
                : 100;

        LocalDate aujourdHui = LocalDate.now();
        BigDecimal cumulEcheances = BigDecimal.ZERO;
        // Les frais d'inscription sont dus dès l'inscription, indépendamment de tout échéancier.
        BigDecimal montantAttenduADate = duInscription;
        List<SituationPaiementDto.EcheanceSituationDto> echeancesDto = new ArrayList<>();
        for (EcheanceScolarite echeance : echeancesNiveau) {
            cumulEcheances = cumulEcheances.add(echeance.getMontant());
            boolean depassee = !echeance.getDateEcheance().isAfter(aujourdHui);
            boolean couverte = payeScolarite.compareTo(cumulEcheances) >= 0;
            if (depassee) {
                montantAttenduADate = montantAttenduADate.add(echeance.getMontant());
            }
            echeancesDto.add(new SituationPaiementDto.EcheanceSituationDto(
                    echeance.getId(), echeance.getLibelle(), echeance.getDateEcheance(), echeance.getMontant(), depassee, couverte));
        }

        boolean enRetard = payeTotal.compareTo(montantAttenduADate) < 0;

        return new SituationPaiementDto(eleveId, anneeScolaireId, duInscription, payeInscription, duScolarite,
                payeScolarite, duTotal, payeTotal, reste, pourcentage, montantAttenduADate, enRetard, grille == null, echeancesDto);
    }

    private BigDecimal sommerParType(List<PaiementScolarite> paiements, TypePaiement type) {
        return paiements.stream()
                .filter(p -> p.getType() == type && !p.estAnnule())
                .map(PaiementScolarite::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaiementScolarite> findSupprimes() {
        return paiementScolariteRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public PaiementScolarite restaurer(UUID id) {
        if (paiementScolariteRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Paiement scolarité", id);
        }
        return findById(id);
    }
}

package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.PartGarant;
import com.gestionscolaire.universite.model.ReglageFinance;
import com.gestionscolaire.universite.model.Relance;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.RelanceRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.FiltreSituation;
import com.gestionscolaire.universite.web.FinanceDtos.LigneSituationDto;
import com.gestionscolaire.universite.web.FinanceDtos.RelanceResultatDto;
import com.gestionscolaire.universite.web.FinanceDtos.SituationFinanciereDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Situation financière d'une année et relances des impayés (EF-FIN-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class RelanceService {

    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final RelanceRepository relanceRepository;
    private final CompteEtudiant compteEtudiant;
    private final SituationService situationService;
    private final AnneeUniversitaireService anneeService;
    private final ReglageFinanceService reglageService;
    private final VueFinance vue;
    private final Messagerie messagerie;
    private final AlerteGarants alerteGarants;
    private final Contacts contacts;
    private final AccesPublic accesPublic;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public SituationFinanciereDto situation(UUID anneeId, String recherche, UUID formationId, FiltreSituation filtre, int page) {
        List<LigneSituationDto> toutes = lignes(anneeId);
        List<LigneSituationDto> trouvees = toutes.stream().filter(l -> (formationId == null || formationId.equals(l.formationId())) && garde(filtre, l.compte())
                && PageListe.correspond(recherche, l.nom(), l.prenom(), l.matricule())).toList();
        return new SituationFinanciereDto(total(toutes.stream().map(LigneSituationDto::compte).toList()), PageListe.formations(toutes, LigneSituationDto::formationId, LigneSituationDto::formation),
                trouvees.size(), PageListe.page(trouvees, page));
    }

    private static boolean garde(FiltreSituation filtre, CompteDto compte) {
        return switch (filtre) {
            case TOUS -> true;
            case RETARD -> compte.retard() > 0;
            case RESTE -> compte.reste() > 0;
            case AVANCE -> compte.avance() > 0;
        };
    }

    List<LigneSituationDto> lignes(UUID anneeId) {
        anneeService.annee(anneeId);
        List<InscriptionUniversitaire> inscriptions = contexte.perimetre().inscriptions(actives(anneeId));
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions);
        Map<UUID, Situation> situations = situationService.situations(eleves.values());
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(inscriptions);
        Map<UUID, List<Relance>> relances = relances(inscriptions);
        Map<UUID, String> formations = vue.formations();
        return inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId()))
                .sorted((a, b) -> VueFinance.parNom().compare(eleves.get(a.getEleveId()), eleves.get(b.getEleveId()))).map(i -> {
                    Eleve e = eleves.get(i.getEleveId());
                    CompteEtudiant.Etat etat = etats.get(i.getId());
                    List<Relance> siennes = relances.getOrDefault(i.getId(), List.of());
                    return new LigneSituationDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), i.getFormationId(), formations.get(i.getFormationId()), i.getNiveau(), i.getStatut(),
                            situations.get(e.getId()), etat.compte(), etat.retardDepuis(), siennes.isEmpty() ? null : siennes.get(0).getEnvoyeeLe(), siennes.size());
                }).toList();
    }

    static CompteDto total(Collection<CompteDto> comptes) {
        return comptes.stream().reduce(new CompteDto(0, 0, 0, 0, 0, 0, 0), (a, b) -> new CompteDto(a.frais() + b.frais(), a.remises() + b.remises(), a.du() + b.du(),
                a.verse() + b.verse(), a.reste() + b.reste(), a.avance() + b.avance(), a.retard() + b.retard()));
    }

    @Transactional(readOnly = true)
    public PlanningService.Document exporter(UUID anneeId, boolean retards) {
        List<List<String>> lignes = lignes(anneeId).stream().filter(l -> !retards || l.compte().retard() > 0).map(l -> List.of(l.matricule(), l.nom(), l.prenom(), l.formation(),
                String.valueOf(l.niveau()), nombre(l.compte().frais()), nombre(l.compte().remises()), nombre(l.compte().verse()), nombre(l.compte().reste()), nombre(l.compte().retard()),
                l.retardDepuis() == null ? "" : l.retardDepuis().format(ControlePlanning.DATE), l.derniereRelance() == null ? "" : l.derniereRelance().format(ControlePlanning.DATE))).toList();
        return new PlanningService.Document((retards ? "impayes-" : "situation-") + anneeService.annee(anneeId).getLibelle() + ".xlsx", ClasseurSimple.generer(retards ? "Impayés" : "Situation",
                List.of("Matricule", "Nom", "Prénom", "Formation", "Année d'études", "Frais", "Bourses et remises", "Versé", "Reste", "En retard", "Retard depuis", "Dernière relance"), lignes));
    }

    private static String nombre(long valeur) {
        return String.valueOf(valeur);
    }

    // --- Relances ---

    /** Relances choisies à la main : la fréquence ne s'applique pas. */
    public RelanceResultatDto relancer(List<UUID> inscriptionIds) {
        List<InscriptionUniversitaire> choisies = inscriptionRepository.findAllById(inscriptionIds).stream()
                .filter(i -> Objects.equals(i.getEtablissementId(), TenantContext.get()) && i.getStatut() != StatutInscription.ANNULEE).toList();
        return envoyer(choisies, 0, 0);
    }

    /** Chaque matin, si l'université l'a choisi : retards des années ouvertes, au rythme fixé. */
    public RelanceResultatDto relancerAutomatiquement() {
        ReglageFinance reglage = reglageService.reglage();
        if (!reglage.isRelanceAuto()) {
            return new RelanceResultatDto(0, 0, 0);
        }
        List<InscriptionUniversitaire> ouvertes = inscriptionRepository.findByEtablissementIdAndStatut(TenantContext.get(), StatutInscription.VALIDEE).stream()
                .filter(i -> anneeService.estOuverte(i.getAnneeId())).toList();
        return envoyer(ouvertes, reglage.getRelanceDelai(), reglage.getRelanceFrequence());
    }

    /** Un étudiant sorti n'est jamais relancé d'ici : il a pu abandonner, ou être décédé. */
    private RelanceResultatDto envoyer(List<InscriptionUniversitaire> inscriptions, int delai, int frequence) {
        contexte.verrouiller("relances");
        ModeleMessage modele = messagerie.modele(TypeMessage.RELANCE);
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions);
        Map<UUID, Situation> situations = situationService.situations(eleves.values());
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(inscriptions);
        Map<UUID, List<Relance>> passees = relances(inscriptions);
        Map<UUID, String> formations = vue.formations();
        Map<UUID, String> annees = new HashMap<>();
        LocalDate jour = LocalDate.now();
        int envoyees = 0;
        int sansContact = 0;
        int ignores = 0;
        for (InscriptionUniversitaire i : inscriptions) {
            Eleve e = eleves.get(i.getEleveId());
            CompteEtudiant.Etat etat = etats.get(i.getId());
            LocalDate depuis = etat.retardDepuis();
            boolean recente = passees.getOrDefault(i.getId(), List.of()).stream().anyMatch(r -> r.getEnvoyeeLe().toLocalDate().plusDays(frequence).isAfter(jour));
            if (e == null || situations.get(e.getId()) == Situation.SORTI || depuis == null || depuis.plusDays(delai).isAfter(jour) || recente) {
                ignores++;
                continue;
            }
            Map<String, String> valeurs = Map.of("prenom", e.getPrenom(), "nom", e.getNom(), "matricule", e.getMatricule(), "formation", formations.get(i.getFormationId()),
                    "annee", annees.computeIfAbsent(i.getAnneeId(), id -> anneeService.annee(id).getLibelle()), "retard", chiffres(etat.compte().retard()),
                    "reste", chiffres(etat.compte().reste()), "echeance", depuis.format(ControlePlanning.DATE), "universite", accesPublic.nomUniversite());
            Messagerie.Texte texte = Messagerie.email(modele, valeurs);
            Messagerie.Avis avis = new Messagerie.Avis(TypeMessage.RELANCE, TypeNotificationInterne.INFO, Messagerie.couper(texte.objet(), 100), texte.contenu(), "/espace-eleve/paiements");
            boolean etudiant = messagerie.etudiant(e, avis, valeurs);
            boolean garant = alerteGarants.prevenir(List.of(e), PartGarant.PAIEMENTS, TypeNotificationInterne.INFO, "Frais de scolarité en retard",
                    x -> "Il reste " + valeurs.get("retard") + " FCFA à régler depuis le " + valeurs.get("echeance") + " pour les frais de scolarité de " + AlerteGarants.nom(x) + ", année " + valeurs.get("annee") + ".");
            if (!etudiant && !garant) {
                sansContact++;
                continue;
            }
            relanceRepository.save(Relance.builder().inscriptionId(i.getId()).montant(etat.compte().retard()).message(Messagerie.couper(texte.contenu(), 3000)).parEmail(modele.isParEmail() && contacts.etudiants(List.of(e)).get(0).email() != null).parApplication(e.getUtilisateur() != null)
                    .envoyeeLe(LocalDateTime.now()).envoyeeParId(contexte.utilisateurId()).build());
            envoyees++;
        }
        if (envoyees > 0) {
            contexte.tracer("RELANCE_IMPAYES", "Relance", TenantContext.get(), null, envoyees + " étudiant(s) relancé(s)");
        }
        return new RelanceResultatDto(envoyees, sansContact, ignores);
    }

    private static String chiffres(long montant) {
        return VueFinance.montant(montant).replace(" FCFA", "");
    }

    private List<InscriptionUniversitaire> actives(UUID anneeId) {
        return inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(anneeId).stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE).toList();
    }

    /** La plus récente d'abord. */
    private Map<UUID, List<Relance>> relances(List<InscriptionUniversitaire> inscriptions) {
        return relanceRepository.findByInscriptionIdInOrderByEnvoyeeLeDesc(inscriptions.stream().map(InscriptionUniversitaire::getId).toList()).stream()
                .collect(Collectors.groupingBy(Relance::getInscriptionId));
    }
}

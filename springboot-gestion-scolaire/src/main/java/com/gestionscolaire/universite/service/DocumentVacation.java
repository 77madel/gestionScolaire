package com.gestionscolaire.universite.service;

import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.universite.model.Contrat;
import com.gestionscolaire.universite.model.DossierEnseignant;
import com.gestionscolaire.universite.model.EtapeHeure;
import com.gestionscolaire.universite.model.ReglageVacation;
import com.gestionscolaire.universite.model.StatutEnseignant;
import com.gestionscolaire.universite.model.StatutEtatVacation;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.web.PlanningDtos.GroupeSeanceDto;
import com.gestionscolaire.universite.web.VacationDtos.EnseignantServiceDto;
import com.gestionscolaire.universite.web.VacationDtos.EtatDetailDto;
import com.gestionscolaire.universite.web.VacationDtos.EtatVacationDto;
import com.gestionscolaire.universite.web.VacationDtos.FicheEnseignantDto;
import com.gestionscolaire.universite.web.VacationDtos.HeureDto;
import com.gestionscolaire.universite.web.VacationDtos.LigneEtatDto;
import com.gestionscolaire.universite.web.VacationDtos.LigneServiceDto;
import com.gestionscolaire.universite.web.VacationDtos.VolumesDto;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Fiche de service, état des heures, contrat de vacation et état de paiement en PDF. */
final class DocumentVacation {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDType1Font NORMAL = PDType1Font.HELVETICA;
    private static final float[] SIGNATURES = {261, 262};

    private DocumentVacation() {
    }

    static PlanningService.Document service(Etablissement etablissement, String annee, FicheEnseignantDto fiche, ReglageVacation reglage) {
        EnseignantServiceDto e = fiche.enseignant();
        return DocumentFinance.document("fiche-service-" + e.matricule() + ".pdf", "Fiche de service " + annee + ", " + e.nom(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, "FICHE DE SERVICE " + annee);
            page.espace(12);
            DocumentFinance.ligne(page, "Enseignant(e)", e.nom() + ", matricule " + e.matricule());
            DocumentFinance.ligne(page, "Statut", (e.statut() == null ? "non renseigné" : statut(e.statut())) + (e.grade() == null ? "" : ", " + e.grade()));
            if (e.specialite() != null) {
                DocumentFinance.ligne(page, "Spécialité", e.specialite());
            }
            if (e.heuresDues() != null) {
                DocumentFinance.ligne(page, "Service dû", e.heuresDues() + " h");
            }
            if (e.heuresMax() != null) {
                DocumentFinance.ligne(page, "Charge maximale", e.heuresMax() + " h");
            }
            page.espace(12);
            float[] colonnes = {213, 70, 60, 60, 60, 60};
            page.rangee(colonnes, GRAS, 9, true, List.of("Enseignement", "Groupes", "Prévues", "Faites", "Validées", "Approuvées"));
            for (LigneServiceDto l : fiche.lignes()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 9, false, rangee(l.ecCode() + " " + l.ecIntitule(), ReferentielPlanning.nommer(l.type(), l.groupes()), l.volumes()));
            }
            page.reserver(PagePdf.LIGNE);
            page.rangee(colonnes, GRAS, 9, false, rangee("Total", "", e.volumes()));
            page.espace(10);
            boolean pese = reglage.getPoidsCm() != 100 || reglage.getPoidsTd() != 100 || reglage.getPoidsTp() != 100;
            page.paragraphe("Service prévu : " + heures(e.service()) + ". Service approuvé : " + heures(e.serviceApprouve()) + "." + (pese ? " Une heure de CM compte pour "
                    + poids(reglage.getPoidsCm()) + ", de TD pour " + poids(reglage.getPoidsTd()) + ", de TP pour " + poids(reglage.getPoidsTp()) + "." : ""), 10);
            for (LigneServiceDto l : fiche.lignes()) {
                if (l.derogation() != null) {
                    page.paragraphe("Dépassement autorisé, " + l.ecCode() + " " + l.type() + " : " + l.derogation(), 9);
                }
            }
            signatures(page, "L'enseignant(e) :", "La direction :");
        });
    }

    static PlanningService.Document heures(Etablissement etablissement, String annee, Enseignant e, List<HeureDto> heures) {
        String nom = ReferentielPlanning.nom(e);
        return DocumentFinance.document("etat-heures-" + e.getMatriculeEnseignant() + ".pdf", "État des heures " + annee + ", " + nom, (document, page) -> {
            DocumentFinance.entete(page, etablissement, "ÉTAT DES HEURES " + annee);
            page.texte(nom + ", matricule " + e.getMatriculeEnseignant() + ". Édité le " + LocalDate.now().format(ControlePlanning.DATE) + ".", NORMAL, 10);
            page.espace(12);
            float[] colonnes = {62, 72, 189, 70, 45, 85};
            page.rangee(colonnes, GRAS, 9, true, List.of("Date", "Horaire", "Enseignement", "Groupes", "Durée", "Suivi"));
            Map<EtapeHeure, Long> minutes = new EnumMap<>(EtapeHeure.class);
            for (HeureDto h : heures) {
                long duree = Duration.between(h.seance().debut(), h.seance().fin()).toMinutes();
                minutes.merge(h.etape(), duree, Long::sum);
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 9, false, List.of(h.seance().debut().format(ControlePlanning.DATE),
                        h.seance().debut().format(ControlePlanning.HEURE) + " - " + h.seance().fin().format(ControlePlanning.HEURE), h.seance().ecIntitule(),
                        ReferentielPlanning.nommer(h.seance().type(), h.seance().groupes().stream().map(GroupeSeanceDto::code).toList()),
                        heures(ServiceEnseignants.heures(duree)), etape(h.etape())));
            }
            page.espace(12);
            for (Map.Entry<EtapeHeure, Long> m : minutes.entrySet()) {
                DocumentFinance.ligne(page, etape(m.getKey()), heures(ServiceEnseignants.heures(m.getValue())));
            }
            signatures(page, "L'enseignant(e) :", "Le responsable :");
        });
    }

    /** prix : prix de l'heure de chaque type au début du contrat, quand le contrat n'en fixe pas. */
    static PlanningService.Document contrat(Etablissement etablissement, Enseignant e, DossierEnseignant dossier, Contrat c, BigDecimal retenue, Map<TypeGroupe, Integer> prix) {
        return DocumentFinance.document("contrat-" + c.getNumero() + ".pdf", "Contrat " + c.getNumero(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, dossier.getStatut() == StatutEnseignant.PERMANENT ? "CONTRAT D'ENSEIGNEMENT" : "CONTRAT DE VACATION");
            page.texte("Numéro " + c.getNumero(), NORMAL, 10);
            page.espace(16);
            page.paragraphe("Entre " + etablissement.getNom() + " (la direction) et " + ReferentielPlanning.nom(e) + ", il est convenu ce qui suit.", 11);
            page.espace(10);
            DocumentFinance.ligne(page, "Enseignant(e)", ReferentielPlanning.nom(e) + ", matricule " + e.getMatriculeEnseignant());
            facultative(page, "Adresse", dossier.getAdresse());
            facultative(page, "Téléphone", e.getTelephone());
            DocumentFinance.ligne(page, "Statut", statut(dossier.getStatut()) + (dossier.getGrade() == null ? "" : ", " + dossier.getGrade()));
            facultative(page, "Employeur principal", dossier.getOrganisme());
            page.espace(10);
            page.texte("Objet", GRAS, 11);
            page.paragraphe(c.getObjet(), 11);
            page.espace(10);
            DocumentFinance.ligne(page, "Durée", c.getFin() == null ? "À partir du " + c.getDebut().format(ControlePlanning.DATE) + ", sans date de fin"
                    : "Du " + c.getDebut().format(ControlePlanning.DATE) + " au " + c.getFin().format(ControlePlanning.DATE));
            if (c.getHeures() != null) {
                DocumentFinance.ligne(page, "Volume", c.getHeures() + " h au plus");
            }
            if (c.getTaux() != null) {
                DocumentFinance.ligne(page, "Prix de l'heure", VueFinance.montant(c.getTaux()));
            } else {
                for (Map.Entry<TypeGroupe, Integer> p : prix.entrySet()) {
                    DocumentFinance.ligne(page, "Prix de l'heure de " + p.getKey(), VueFinance.montant(p.getValue()));
                }
            }
            if (retenue.signum() > 0) {
                DocumentFinance.ligne(page, "Retenue", pourcentage(retenue) + " du montant brut");
            }
            page.espace(10);
            page.paragraphe("Seules les heures données, validées par le responsable puis approuvées par la direction sont payées.", 10);
            if (c.getArreteLe() != null) {
                page.paragraphe("Contrat arrêté le " + c.getArreteLe().format(ControlePlanning.DATE) + ". Motif : " + c.getMotif(), 10);
            }
            page.espace(10);
            page.texte("Fait en deux exemplaires, le ........................................", NORMAL, 10);
            signatures(page, "L'enseignant(e) :", "La direction :");
        });
    }

    static PlanningService.Document etat(Etablissement etablissement, String annee, EtatDetailDto detail, DossierEnseignant dossier) {
        EtatVacationDto e = detail.etat();
        return DocumentFinance.document("etat-vacation-" + e.numero() + ".pdf", "État de vacation " + e.numero(), (document, page) -> {
            DocumentFinance.entete(page, etablissement, "ÉTAT DE VACATION" + (e.statut() == StatutEtatVacation.ANNULE ? " : ANNULÉ" : ""));
            page.texte("Numéro " + e.numero() + ", année " + annee + ", heures jusqu'au " + e.jusquAu().format(ControlePlanning.DATE), NORMAL, 10);
            page.espace(12);
            DocumentFinance.ligne(page, "Enseignant(e)", e.enseignant());
            DocumentFinance.ligne(page, "Statut", statut(dossier.getStatut()) + (dossier.getGrade() == null ? "" : ", " + dossier.getGrade()));
            facultative(page, "À payer sur", dossier.getPaiement());
            page.espace(12);
            float[] colonnes = {60, 168, 60, 55, 55, 55, 70};
            page.rangee(colonnes, GRAS, 9, true, List.of("Date", "Enseignement", "Groupes", "Dans service", "À payer", "Prix/h", "Montant"));
            for (LigneEtatDto l : detail.lignes()) {
                page.reserver(PagePdf.LIGNE);
                page.rangee(colonnes, NORMAL, 9, false, List.of(l.debut().format(ControlePlanning.DATE), l.ecIntitule(), ReferentielPlanning.nommer(l.type(), l.groupes()),
                        l.service() == 0 ? "-" : heures(ServiceEnseignants.heures(l.service())), l.payees() == 0 ? "-" : heures(ServiceEnseignants.heures(l.payees())),
                        l.payees() == 0 ? "-" : VueFinance.montant(l.taux()).replace(" FCFA", ""), l.payees() == 0 ? "-" : VueFinance.montant(l.montant())));
            }
            page.espace(12);
            DocumentFinance.ligne(page, "Heures payées", heures(ServiceEnseignants.heures(detail.lignes().stream().mapToLong(LigneEtatDto::payees).sum())));
            DocumentFinance.ligne(page, "Montant brut", VueFinance.montant(e.brut()));
            if (e.retenue() > 0) {
                DocumentFinance.ligne(page, "Retenue de " + pourcentage(e.tauxRetenue()), "- " + VueFinance.montant(e.retenue()));
            }
            page.texte("Net à payer : " + VueFinance.montant(e.net()), GRAS, 12);
            page.espace(8);
            if (e.payeLe() != null) {
                page.paragraphe("Payé le " + e.payeLe().format(ControlePlanning.DATE) + ", " + DocumentFinance.mode(e.mode()) + (e.reference() == null ? "" : ", référence " + e.reference()) + ".", 10);
            }
            if (e.motif() != null) {
                page.paragraphe("Annulé. Motif : " + e.motif(), 10);
            }
            signatures(page, "L'enseignant(e) :", "La direction :");
        });
    }

    private static List<String> rangee(String nom, String groupes, VolumesDto v) {
        return List.of(nom, groupes, heures(v.prevues()), heures(v.faites()), heures(v.validees()), heures(v.approuvees()));
    }

    private static void facultative(PagePdf page, String nom, String valeur) throws IOException {
        if (valeur != null && !valeur.isBlank()) {
            DocumentFinance.ligne(page, nom, valeur);
        }
    }

    private static void signatures(PagePdf page, String gauche, String droite) throws IOException {
        page.reserver(80);
        page.espace(30);
        page.colonnes(SIGNATURES, NORMAL, 10, List.of(gauche, droite));
    }

    /** « 12,5 h ». */
    static String heures(double valeur) {
        return BigDecimal.valueOf(valeur).stripTrailingZeros().toPlainString().replace('.', ',') + " h";
    }

    private static String poids(int pourcent) {
        return heures(pourcent / 100d);
    }

    private static String pourcentage(BigDecimal taux) {
        return taux.stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    private static String statut(StatutEnseignant statut) {
        return switch (statut) {
            case PERMANENT -> "Permanent";
            case VACATAIRE -> "Vacataire";
            case MISSIONNAIRE -> "Missionnaire";
        };
    }

    static String statut(StatutEtatVacation statut) {
        return switch (statut) {
            case A_PAYER -> "À payer";
            case PAYE -> "Payé";
            case ANNULE -> "Annulé";
        };
    }

    private static String etape(EtapeHeure etape) {
        return switch (etape) {
            case NON_DECLAREE -> "Non déclarée";
            case A_VALIDER -> "À valider";
            case A_APPROUVER -> "À approuver";
            case APPROUVEE -> "Approuvée";
            case EN_PAIEMENT -> "En paiement";
            case PAYEE -> "Payée";
        };
    }
}

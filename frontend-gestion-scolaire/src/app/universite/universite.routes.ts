import { Route } from '@angular/router';
import { Page404Component } from '../authentication/page404/page404.component';
import { TableauDeBordUniversiteComponent } from './tableau-de-bord/tableau-de-bord-universite.component';
import { EtatTutelleDetailComponent } from './statistiques/etat-tutelle-detail.component';
import { EtatsTutelleComponent } from './statistiques/etats-tutelle.component';
import { ReglageStatistiquesComponent } from './statistiques/reglage-statistiques.component';
import { StatistiquesComponent } from './statistiques/statistiques.component';
import { StructureComponent } from './structure/structure.component';
import { FormationsComponent } from './formations/formations.component';
import { AnneesComponent } from './annees/annees.component';
import { AnneeDetailComponent } from './annees/annee-detail.component';
import { GroupesComponent } from './groupes/groupes.component';
import { CampagnesComponent } from './admissions/campagnes.component';
import { CandidaturesComponent } from './admissions/candidatures.component';
import { CandidatureComponent } from './admissions/candidature.component';
import { InscriptionsComponent } from './inscriptions/inscriptions.component';
import { InscriptionDetailComponent } from './inscriptions/inscription-detail.component';
import { ReinscriptionsComponent } from './inscriptions/reinscriptions.component';
import { CartesComponent } from './cartes/cartes.component';
import { DepartsComponent } from './departs/departs.component';
import { PlanningComponent } from './planning/planning.component';
import { AffectationsComponent } from './planning/affectations.component';
import { ContraintesComponent } from './planning/contraintes.component';
import { MonPlanningComponent } from './planning/mon-planning.component';
import { AppelsComponent } from './presences/appels.component';
import { AppelComponent } from './presences/appel.component';
import { AssiduiteComponent } from './presences/assiduite.component';
import { JustificatifsComponent } from './presences/justificatifs.component';
import { MesAbsencesComponent } from './presences/mes-absences.component';
import { ReglageEvaluationComponent } from './evaluations/reglage-evaluation.component';
import { CoursNotesComponent } from './evaluations/cours-notes.component';
import { CoursDetailComponent } from './evaluations/cours-detail.component';
import { DoubleCorrectionComponent } from './evaluations/double-correction.component';
import { SecondeFeuilleComponent } from './evaluations/seconde-feuille.component';
import { FeuilleNotesComponent } from './evaluations/feuille-notes.component';
import { ExamensComponent } from './examens/examens.component';
import { CorrectionsNotesComponent } from './evaluations/corrections.component';
import { MoyennesComponent } from './evaluations/moyennes.component';
import { MesEpreuvesComponent } from './evaluations/mes-epreuves.component';
import { JurysComponent } from './jurys/jurys.component';
import { DiplomesComponent } from './diplomes/diplomes.component';
import { DeliberationComponent } from './jurys/deliberation.component';
import { SituationComponent } from './finances/situation.component';
import { CaisseComponent } from './finances/caisse.component';
import { RemisesComponent } from './finances/remises.component';
import { MobilesComponent } from './finances/mobiles.component';
import { EncaissementsComponent } from './finances/encaissements.component';
import { ReglageFinancesComponent } from './finances/reglage-finances.component';
import { MesPaiementsComponent } from './finances/mes-paiements.component';
import { DemandesComponent } from './demandes/demandes.component';
import { MesDemandesComponent } from './demandes/mes-demandes.component';
import { ReglageDemandesComponent } from './demandes/reglage-demandes.component';
import { MemoireDetailComponent } from './stages/memoire-detail.component';
import { MemoiresComponent } from './stages/memoires.component';
import { CatalogueComponent } from './bibliotheque/catalogue.component';
import { MaBibliothequeComponent } from './bibliotheque/ma-bibliotheque.component';
import { OuvrageDetailComponent } from './bibliotheque/ouvrage-detail.component';
import { PretsComponent } from './bibliotheque/prets.component';
import { ReglageBibliothequeComponent } from './bibliotheque/reglage-bibliotheque.component';
import { MonMemoireComponent } from './stages/mon-memoire.component';
import { ReglageStagesComponent } from './stages/reglage-stages.component';
import { StagesComponent } from './stages/stages.component';
import { MaquetteListComponent } from './maquettes/maquette-list.component';
import { MaquetteDetailComponent } from './maquettes/maquette-detail.component';
import { AccueilEnseignantComponent } from './accueil-enseignant/accueil-enseignant.component';
import { AvisRecusComponent } from './avis/avis-recus.component';
import { EnqueteDetailComponent } from './avis/enquete-detail.component';
import { EnquetesComponent } from './avis/enquetes.component';
import { MesAvisComponent } from './avis/mes-avis.component';
import { ReglageEnquetesComponent } from './avis/reglage-enquetes.component';
import { DevoirDetailComponent } from './cours/devoir-detail.component';
import { EspaceCoursComponent } from './cours/espace-cours.component';
import { ListeCoursComponent } from './cours/liste-cours.component';
import { ReglageCoursComponent } from './cours/reglage-cours.component';
import { EnseignantUniversiteDetailComponent } from './vacations/enseignant-detail.component';
import { EnseignantsUniversiteComponent } from './vacations/enseignants.component';
import { EtatVacationDetailComponent } from './vacations/etat-detail.component';
import { EtatsVacationComponent } from './vacations/etats-vacation.component';
import { HeuresUniversiteComponent } from './vacations/heures.component';
import { MesHeuresComponent } from './vacations/mes-heures.component';
import { ReglageVacationsComponent } from './vacations/reglage-vacations.component';
import { DroitsComponent } from './droits/droits.component';
import { ArchivesComponent } from './dossiers/archives.component';
import { DossierComponent } from './dossiers/dossier.component';
import { DossiersComponent } from './dossiers/dossiers.component';
import { DoublonsComponent } from './dossiers/doublons.component';
import { PiecesARenouvelerComponent } from './dossiers/pieces-a-renouveler.component';
import { SanctionsComponent } from './dossiers/sanctions.component';
import { EspaceGarantComponent } from './garants/espace-garant.component';
import { GarantsComponent } from './garants/garants.component';
import { MesGarantsComponent } from './garants/mes-garants.component';
import { AnnoncesComponent } from './messages/annonces.component';
import { EnvoisComponent } from './messages/envois.component';
import { ReglageMessagesComponent } from './messages/reglage-messages.component';
import { JournalComponent } from './securite/journal.component';
import { SecuriteComponent } from './securite/securite.component';
import { SessionsComponent } from './securite/sessions.component';

/** /dashboard d'une université : mêmes adresses que l'école, pour que tous les liens « accueil » y mènent. */
export const TABLEAU_DE_BORD_UNIVERSITE_ROUTE: Route[] = [
  { path: '', redirectTo: 'main', pathMatch: 'full' },
  { path: 'main', component: TableauDeBordUniversiteComponent },
  { path: '**', component: Page404Component },
];

/** Tableau de bord de l'enseignant d'une université, à l'adresse de celui de l'école. */
export const ACCUEIL_ENSEIGNANT_ROUTE: Route[] = [{ path: '', component: AccueilEnseignantComponent }];

export const MES_HEURES_ROUTE: Route[] = [{ path: '', component: MesHeuresComponent }];
export const AVIS_RECUS_ROUTE: Route[] = [{ path: '', component: AvisRecusComponent }];
export const ESPACE_GARANT_ROUTE: Route[] = [
  { path: 'dossier', component: EspaceGarantComponent },
  { path: '**', redirectTo: 'dossier' },
];
export const MES_GARANTS_ROUTE: Route[] = [{ path: '', component: MesGarantsComponent }];
export const MES_AVIS_ROUTE: Route[] = [{ path: '', component: MesAvisComponent }];

/** Emploi du temps de l'étudiant et de l'enseignant d'une université, aux mêmes adresses que l'école. */
export const MON_PLANNING_ROUTE: Route[] = [{ path: '', component: MonPlanningComponent }];

/** Appel d'une université, à la même adresse que celui de l'école. */
export const APPEL_UNIVERSITE_ROUTE: Route[] = [
  { path: '', component: AppelsComponent },
  { path: ':id', component: AppelComponent },
];

export const MES_ABSENCES_ROUTE: Route[] = [{ path: '', component: MesAbsencesComponent }];

/** Épreuves et notes d'une université, aux adresses de celles de l'école. */
export const NOTES_UNIVERSITE_ROUTE: Route[] = [
  { path: '', component: CoursNotesComponent },
  { path: 'notes/:id', component: FeuilleNotesComponent },
  { path: 'double-correction/:id', component: DoubleCorrectionComponent },
  { path: 'seconde-correction/:id', component: SecondeFeuilleComponent },
  { path: ':annee/:ec', component: CoursDetailComponent },
];

export const MES_EPREUVES_ROUTE: Route[] = [{ path: '', component: MesEpreuvesComponent }];

export const MES_PAIEMENTS_ROUTE: Route[] = [{ path: '', component: MesPaiementsComponent }];

export const MES_DEMANDES_ROUTE: Route[] = [{ path: '', component: MesDemandesComponent }];
export const MON_MEMOIRE_ROUTE: Route[] = [{ path: '', component: MonMemoireComponent }];
export const MA_BIBLIOTHEQUE_ROUTE: Route[] = [{ path: '', component: MaBibliothequeComponent }];

/** Cours de l'étudiant, à l'adresse de ceux de l'école. */
export const MES_COURS_ROUTE: Route[] = [
  { path: '', component: ListeCoursComponent },
  { path: ':annee/:ec', component: EspaceCoursComponent },
];

/** Écrans du bibliothécaire : toute autre adresse de l'espace université le ramène au catalogue. */
export const BIBLIOTHEQUE_ROUTE: Route[] = [
  { path: 'bibliotheque', component: CatalogueComponent },
  { path: 'bibliotheque/:id', component: OuvrageDetailComponent },
  { path: 'prets', component: PretsComponent },
  { path: 'reglages-bibliotheque', component: ReglageBibliothequeComponent },
  { path: '**', redirectTo: 'bibliotheque' },
];

export const UNIVERSITE_ROUTE: Route[] = [
  { path: '', redirectTo: '/dashboard/main', pathMatch: 'full' },
  { path: 'structure', component: StructureComponent },
  { path: 'cours', component: ListeCoursComponent },
  { path: 'cours/reglage', component: ReglageCoursComponent },
  { path: 'cours/devoirs/:id', component: DevoirDetailComponent },
  { path: 'cours/:annee/:ec', component: EspaceCoursComponent },
  { path: 'formations', component: FormationsComponent },
  { path: 'maquettes', component: MaquetteListComponent },
  { path: 'maquettes/:id', component: MaquetteDetailComponent },
  { path: 'annees', component: AnneesComponent },
  { path: 'annees/:id', component: AnneeDetailComponent },
  { path: 'groupes', component: GroupesComponent },
  { path: 'admissions', component: CampagnesComponent },
  { path: 'admissions/:campagneId', component: CandidaturesComponent },
  { path: 'admissions/:campagneId/nouvelle', component: CandidatureComponent },
  { path: 'candidatures/:id', component: CandidatureComponent },
  { path: 'inscriptions', component: InscriptionsComponent },
  { path: 'inscriptions/en-ligne', component: ReinscriptionsComponent },
  { path: 'inscriptions/:id', component: InscriptionDetailComponent },
  { path: 'cartes', component: CartesComponent },
  { path: 'departs', component: DepartsComponent },
  { path: 'garants', component: GarantsComponent },
  { path: 'etudiants', component: DossiersComponent },
  { path: 'etudiants/:id', component: DossierComponent },
  { path: 'pieces', component: PiecesARenouvelerComponent },
  { path: 'sanctions', component: SanctionsComponent },
  { path: 'doublons', component: DoublonsComponent },
  { path: 'archives', component: ArchivesComponent },
  { path: 'demandes', component: DemandesComponent },
  { path: 'reglages-demandes', component: ReglageDemandesComponent },
  { path: 'stages', component: StagesComponent },
  { path: 'memoires', component: MemoiresComponent },
  { path: 'memoires/:id', component: MemoireDetailComponent },
  { path: 'reglages-stages', component: ReglageStagesComponent },
  { path: 'bibliotheque', component: CatalogueComponent },
  { path: 'bibliotheque/:id', component: OuvrageDetailComponent },
  { path: 'prets', component: PretsComponent },
  { path: 'reglages-bibliotheque', component: ReglageBibliothequeComponent },
  { path: 'ma-bibliotheque', component: MaBibliothequeComponent },
  { path: 'emploi-du-temps', component: PlanningComponent },
  { path: 'affectations', component: AffectationsComponent },
  { path: 'vacations', component: EnseignantsUniversiteComponent },
  { path: 'vacations/enseignants/:id', component: EnseignantUniversiteDetailComponent },
  { path: 'heures', component: HeuresUniversiteComponent },
  { path: 'etats-vacation', component: EtatsVacationComponent },
  { path: 'etats-vacation/:id', component: EtatVacationDetailComponent },
  { path: 'reglages-vacations', component: ReglageVacationsComponent },
  { path: 'avis', component: EnquetesComponent },
  { path: 'avis/reglage', component: ReglageEnquetesComponent },
  { path: 'avis/:id', component: EnqueteDetailComponent },
  { path: 'jours-feries', component: ContraintesComponent },
  { path: 'assiduite', component: AssiduiteComponent },
  { path: 'justificatifs', component: JustificatifsComponent },
  { path: 'examens', component: ExamensComponent },
  { path: 'moyennes', component: MoyennesComponent },
  { path: 'corrections', component: CorrectionsNotesComponent },
  { path: 'jurys', component: JurysComponent },
  { path: 'jurys/:id', component: DeliberationComponent },
  { path: 'diplomes', component: DiplomesComponent },
  { path: 'finances', component: SituationComponent },
  { path: 'caisse', component: CaisseComponent },
  { path: 'remises', component: RemisesComponent },
  { path: 'paiements-mobiles', component: MobilesComponent },
  { path: 'encaissements', component: EncaissementsComponent },
  { path: 'reglages-finances', component: ReglageFinancesComponent },
  { path: 'statistiques', component: StatistiquesComponent },
  { path: 'statistiques/reglage', component: ReglageStatistiquesComponent },
  { path: 'statistiques/etats', component: EtatsTutelleComponent },
  { path: 'statistiques/etats/:id', component: EtatTutelleDetailComponent },
  { path: 'annonces', component: AnnoncesComponent },
  { path: 'messages', component: EnvoisComponent },
  { path: 'reglages-messages', component: ReglageMessagesComponent },
  { path: 'securite', component: SecuriteComponent },
  { path: 'droits', component: DroitsComponent },
  { path: 'sessions', component: SessionsComponent },
  { path: 'journal', component: JournalComponent },
  { path: 'regles-evaluation', component: ReglageEvaluationComponent },
  { path: '**', component: Page404Component },
];

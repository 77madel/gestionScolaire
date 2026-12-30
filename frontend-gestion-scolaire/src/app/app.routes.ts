import { inject } from '@angular/core';
import { Route, Router } from '@angular/router';
import { MainLayoutComponent } from './layout/app-layout/main-layout/main-layout.component';
import { AuthGuard } from './core/guard/auth.guard';
import { RoleGuard } from './core/guard/role.guard';
import { Role } from './core/models/api/enums';
import { AuthLayoutComponent } from './layout/app-layout/auth-layout/auth-layout.component';
import { Page404Component } from './authentication/page404/page404.component';
import { bibliothecaireGuard, garantGuard, universiteGuard } from './universite/universite.guard';

/** Rôles "personnel d'établissement" - écrans /ecole/** et /dashboard génériques (hors ADMINISTRATEUR seul). */
const STAFF: Role[] = [Role.ADMINISTRATEUR, Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE, Role.ENSEIGNANT];
/** Accueil du personnel : dans une école, aussi la surveillance et l'économe. */
const PERSONNEL: Role[] = [...STAFF, Role.SURVEILLANCE, Role.ECONOME];

/**
 * Écrans de gestion administrative jamais accessibles à un compte ENSEIGNANT (données financières,
 * dossiers élèves complets - création/suppression incluses -, infrastructure de l'établissement) :
 * un enseignant dispose de ses propres écrans dédiés (espace-enseignant/**, appel, notes) pour ses
 * besoins pédagogiques courants - cf. DepenseController pour le cas financier.
 */
const STAFF_SANS_ENSEIGNANT: Role[] = [Role.ADMINISTRATEUR, Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE];

/** Décisions de fin d'année et examens : comme côté serveur (SecurityConfig). */
const DIRECTION: Role[] = [Role.ADMINISTRATEUR, Role.RESPONSABLE_PEDAGOGIQUE];

export const APP_ROUTE: Route[] = [
    {
        path: '',
        component: MainLayoutComponent,
        canActivate: [AuthGuard],
        children: [
            { path: '', redirectTo: '/authentication/signin', pathMatch: 'full' },
            // Espace université : même adresse d'accueil que les écoles, autre tableau de bord. Pour tout
            // autre profil, universiteGuard ignore ces routes et la suivante s'applique.
            {
                // L'enseignant a le sien : RoleGuard l'y renvoie.
                path: 'dashboard',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: STAFF.filter((r) => r !== Role.ENSEIGNANT), module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.TABLEAU_DE_BORD_UNIVERSITE_ROUTE),
            },
            {
                path: 'universite',
                canMatch: [bibliothecaireGuard, universiteGuard],
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.BIBLIOTHEQUE_ROUTE),
            },
            {
                path: 'universite',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: STAFF, module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.UNIVERSITE_ROUTE),
            },
            {
                path: 'espace-enseignant/tableau-de-bord',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.ACCUEIL_ENSEIGNANT_ROUTE),
            },
            {
                path: 'espace-enseignant/heures',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_HEURES_ROUTE),
            },
            {
                path: 'espace-enseignant/avis',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.AVIS_RECUS_ROUTE),
            },
            // Le garant d'un étudiant : toutes les adresses de l'espace élève mènent à son seul écran.
            {
                path: 'espace-eleve',
                canMatch: [garantGuard, universiteGuard],
                data: { module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.ESPACE_GARANT_ROUTE),
            },
            {
                path: 'espace-eleve/garants',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_GARANTS_ROUTE),
            },
            {
                path: 'espace-eleve/avis',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_AVIS_ROUTE),
            },
            {
                path: 'espace-enseignant/emploi-du-temps',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MON_PLANNING_ROUTE),
            },
            {
                path: 'espace-eleve/emploi-du-temps',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MON_PLANNING_ROUTE),
            },
            {
                path: 'ecole/appel',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: STAFF, module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.APPEL_UNIVERSITE_ROUTE),
            },
            {
                path: 'ecole/evaluations',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: STAFF, module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.NOTES_UNIVERSITE_ROUTE),
            },
            {
                path: 'ecole/notes',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: STAFF, module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.NOTES_UNIVERSITE_ROUTE),
            },
            {
                path: 'espace-eleve/bulletins',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_EPREUVES_ROUTE),
            },
            {
                path: 'espace-eleve/paiements',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_PAIEMENTS_ROUTE),
            },
            {
                path: 'espace-eleve/demandes',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_DEMANDES_ROUTE),
            },
            {
                path: 'espace-eleve/memoire',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MON_MEMOIRE_ROUTE),
            },
            {
                path: 'espace-eleve/cours',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_COURS_ROUTE),
            },
            {
                path: 'espace-eleve/bibliotheque',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MA_BIBLIOTHEQUE_ROUTE),
            },
            {
                path: 'espace-eleve/absences',
                canMatch: [universiteGuard],
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE], module: 'LMD' },
                loadChildren: () =>
                    import('./universite/universite.routes').then((m) => m.MES_ABSENCES_ROUTE),
            },
            {
                path: 'dashboard',
                canActivate: [RoleGuard],
                data: { roles: PERSONNEL },
                loadChildren: () =>
                    import('./dashboard/dashboard.routes').then((m) => m.DASHBOARD_ROUTE),
            },
            {
                path: 'mon-compte',
                loadChildren: () =>
                    import('./mon-compte/mon-compte.routes').then((m) => m.MON_COMPTE_ROUTE),
            },
            {
                // Accessible à tout rôle connecté, pas de RoleGuard - cf. GuideComponent qui
                // adapte lui-même son contenu au rôle réellement connecté.
                path: 'guide',
                loadChildren: () =>
                    import('./guide/guide.routes').then((m) => m.GUIDE_ROUTE),
            },
            {
                path: 'espace-enseignant/tableau-de-bord',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadChildren: () =>
                    import('./espace-enseignant/tableau-de-bord/tableau-de-bord-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_TABLEAU_DE_BORD_ROUTE),
            },
            {
                path: 'espace-enseignant/emploi-du-temps',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadChildren: () =>
                    import('./espace-enseignant/emploi-du-temps/emploi-du-temps-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'espace-enseignant/devoirs',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadChildren: () =>
                    import('./espace-enseignant/devoirs/devoirs-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_DEVOIRS_ROUTE),
            },
            {
                path: 'espace-eleve/devoirs',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/devoirs/devoirs-eleve.routes').then((m) => m.ESPACE_ELEVE_DEVOIRS_ROUTE),
            },
            {
                path: 'espace-enseignant/mes-cours/:id',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadChildren: () =>
                    import('./espace-enseignant/mes-cours/detail/mes-cours-detail.routes').then((m) => m.ESPACE_ENSEIGNANT_MES_COURS_DETAIL_ROUTE),
            },
            {
                path: 'espace-enseignant/mes-cours',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadChildren: () =>
                    import('./espace-enseignant/mes-cours/liste/mes-cours-liste.routes').then((m) => m.ESPACE_ENSEIGNANT_MES_COURS_ROUTE),
            },
            {
                path: 'espace-eleve/dossier',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/dossier/dossier.routes').then((m) => m.ESPACE_ELEVE_DOSSIER_ROUTE),
            },
            {
                path: 'espace-eleve/emploi-du-temps',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/emploi-du-temps/emploi-du-temps-eleve.routes').then((m) => m.ESPACE_ELEVE_EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'espace-eleve/bulletins',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/bulletins/bulletins-eleve.routes').then((m) => m.ESPACE_ELEVE_BULLETINS_ROUTE),
            },
            {
                path: 'espace-eleve/cours',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/cours/cours.routes').then((m) => m.ESPACE_ELEVE_COURS_ROUTE),
            },
            {
                path: 'espace-eleve/fil',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/fil/fil.routes').then((m) => m.ESPACE_ELEVE_FIL_ROUTE),
            },
            {
                path: 'espace-eleve/absences',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadChildren: () =>
                    import('./espace-eleve/absences/absences.routes').then((m) => m.ESPACE_ELEVE_ABSENCES_ROUTE),
            },
            {
                path: 'ecole/annees-scolaires',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: [] },
                loadChildren: () =>
                    import('./ecole/annees-scolaires/annees-scolaires.routes').then((m) => m.ANNEES_SCOLAIRES_ROUTE),
            },
            {
                path: 'ecole/periodes',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['PERIODES_GERER'] },
                loadChildren: () =>
                    import('./ecole/periodes/periodes.routes').then((m) => m.PERIODES_ROUTE),
            },
            // L'université a son propre dossier de l'étudiant.
            // Pas de redirectTo : le routeur l'applique sans consulter canMatch, donc aussi dans une école.
            {
                path: 'ecole/eleves',
                canMatch: [universiteGuard],
                canActivate: [() => inject(Router).createUrlTree(['/universite/etudiants'])],
                children: [{ path: '**', children: [] }],
            },
            {
                path: 'ecole/eleves',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['ELEVES_LISTE'] },
                loadChildren: () =>
                    import('./ecole/eleves/eleves.routes').then((m) => m.ELEVES_ROUTE),
            },
            {
                path: 'ecole/inscriptions',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ELEVES_DOSSIER'] },
                loadChildren: () =>
                    import('./ecole/inscriptions/inscriptions.routes').then((m) => m.INSCRIPTIONS_ROUTE),
            },
            {
                path: 'ecole/tuteurs',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ELEVES_DOSSIER'] },
                loadChildren: () =>
                    import('./ecole/tuteurs/tuteurs.routes').then((m) => m.TUTEURS_ROUTE),
            },
            {
                path: 'ecole/cartes-eleves',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['CARTES_VOIR'] },
                loadChildren: () =>
                    import('./ecole/cartes-eleves/cartes-eleves.routes').then((m) => m.CARTES_ELEVES_ROUTE),
            },
            {
                path: 'ecole/absences',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ABSENCES_VOIR'] },
                loadChildren: () =>
                    import('./ecole/absences/absences.routes').then((m) => m.ABSENCES_ROUTE),
            },
            {
                path: 'ecole/vie-scolaire',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['DISCIPLINE_VOIR', 'BILLETS', 'MANUELS'] },
                loadChildren: () => import('./ecole/vie-scolaire/vie-scolaire.routes').then((m) => m.VIE_SCOLAIRE_ROUTE),
            },
            {
                path: 'ecole/comportement',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT], enseignant: true },
                loadComponent: () => import('./ecole/vie-scolaire/faits.component').then((m) => m.FaitsComponent),
            },
            {
                path: 'ecole/statistiques',
                canActivate: [RoleGuard],
                data: { roles: DIRECTION, droits: ['STATISTIQUES'] },
                loadChildren: () => import('./ecole/statistiques/statistiques.routes').then((m) => m.STATISTIQUES_ECOLE_ROUTE),
            },
            {
                path: 'ecole/mes-resultats',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadComponent: () => import('./ecole/statistiques/resultats.component').then((m) => m.ResultatsComponent),
            },
            {
                path: 'ecole/cahier-de-textes',
                canActivate: [RoleGuard],
                data: { roles: DIRECTION, droits: ['CAHIER'] },
                loadComponent: () => import('./ecole/cahier-de-textes/cahier-de-textes.component').then((m) => m.CahierDeTextesComponent),
            },
            {
                path: 'ecole/mon-cahier',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadComponent: () => import('./ecole/cahier-de-textes/mon-cahier.component').then((m) => m.MonCahierComponent),
            },
            {
                path: 'ecole/personnel',
                canActivate: [RoleGuard],
                data: { roles: DIRECTION, droits: ['HEURES_VOIR', 'ENSEIGNANTS_ABSENCES', 'ENSEIGNANTS_GERER'] },
                loadChildren: () => import('./ecole/personnel/personnel.routes').then((m) => m.PERSONNEL_ECOLE_ROUTE),
            },
            {
                path: 'ecole/mon-dossier',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadComponent: () => import('./ecole/personnel/mon-dossier.component').then((m) => m.MonDossierComponent),
            },
            {
                // Ouvert à tous les comptes d'une école.
                path: 'signalements',
                loadComponent: () => import('./signalements/signalements.component').then((m) => m.SignalementsComponent),
            },
            {
                path: 'espace-eleve/vie-scolaire',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadComponent: () => import('./espace-eleve/vie-scolaire/vie-scolaire-famille.component').then((m) => m.VieScolaireFamilleComponent),
            },
            {
                path: 'espace-eleve/donnees',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadComponent: () => import('./espace-eleve/donnees/donnees-famille.component').then((m) => m.DonneesFamilleComponent),
            },
            {
                path: 'ecole/messages',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ANNONCES'] },
                loadChildren: () =>
                    import('./ecole/messages/messages.routes').then((m) => m.MESSAGES_ECOLE_ROUTE),
            },
            {
                path: 'ecole/decisions-fin-annee',
                canActivate: [RoleGuard],
                data: { roles: DIRECTION, droits: ['PASSAGE'] },
                loadChildren: () =>
                    import('./ecole/decisions-fin-annee/decisions-fin-annee.routes').then((m) => m.DECISIONS_FIN_ANNEE_ROUTE),
            },
            {
                path: 'ecole/examens',
                canActivate: [RoleGuard],
                data: { roles: DIRECTION, droits: ['EXAMENS'] },
                loadChildren: () =>
                    import('./ecole/examens/examens.routes').then((m) => m.EXAMENS_ROUTE),
            },
            {
                path: 'ecole/mes-examens',
                canActivate: [RoleGuard],
                data: { roles: [Role.ENSEIGNANT] },
                loadComponent: () => import('./ecole/examens/mes-examens.component').then((m) => m.MesExamensComponent),
            },
            {
                path: 'ecole/anciens-eleves',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['ANCIENS'] },
                loadComponent: () => import('./ecole/anciens-eleves/anciens-eleves.component').then((m) => m.AnciensElevesComponent),
            },
            {
                path: 'ecole/sorties-eleves',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['SORTIES_GERER'] },
                loadChildren: () =>
                    import('./ecole/sorties-eleves/sorties-eleves.routes').then((m) => m.SORTIES_ELEVES_ROUTE),
            },
            {
                path: 'ecole/documents',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR], droits: ['DOCUMENTS_DELIVRER'] },
                loadChildren: () =>
                    import('./ecole/documents/documents.routes').then((m) => m.DOCUMENTS_ECOLE_ROUTE),
            },
            {
                path: 'espace-eleve/examens',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadComponent: () => import('./espace-eleve/examens/examens-famille.component').then((m) => m.ExamensFamilleComponent),
            },
            {
                path: 'espace-eleve/documents',
                canActivate: [RoleGuard],
                data: { roles: [Role.ELEVE, Role.PARENT] },
                loadComponent: () => import('./espace-eleve/documents/documents-famille.component').then((m) => m.DocumentsFamilleComponent),
            },
            {
                path: 'espace-eleve/messages',
                canActivate: [RoleGuard],
                data: { roles: [Role.PARENT] },
                loadComponent: () => import('./espace-eleve/messages/messages-famille.component').then((m) => m.MessagesFamilleComponent),
            },
            {
                path: 'espace-eleve/rendez-vous',
                canActivate: [RoleGuard],
                data: { roles: [Role.PARENT] },
                loadComponent: () => import('./espace-eleve/messages/rendez-vous-famille.component').then((m) => m.RendezVousFamilleComponent),
            },
            {
                path: 'espace-eleve/frais',
                canActivate: [RoleGuard],
                data: { roles: [Role.PARENT] },
                loadComponent: () => import('./espace-eleve/frais/frais-famille.component').then((m) => m.FraisFamilleComponent),
            },
            {
                path: 'ecole/paiements-scolarite',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['PAIEMENTS_ENCAISSER', 'PAIEMENTS_ENSEMBLE', 'TARIFS_GERER', 'CAISSES_CONTROLER'] },
                loadChildren: () =>
                    import('./ecole/paiements-scolarite/paiements-scolarite.routes').then((m) => m.PAIEMENTS_SCOLARITE_ROUTE),
            },
            {
                path: 'ecole/depenses',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['DEPENSES'] },
                loadChildren: () =>
                    import('./ecole/depenses/depenses.routes').then((m) => m.DEPENSES_ROUTE),
            },
            {
                path: 'ecole/transferts-eleves',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadChildren: () =>
                    import('./ecole/transferts-eleves/transferts-eleves.routes').then((m) => m.TRANSFERTS_ELEVES_ROUTE),
            },
            {
                path: 'ecole/evaluations',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['NOTES_VOIR'] },
                loadChildren: () =>
                    import('./ecole/evaluations/evaluations.routes').then((m) => m.EVALUATIONS_ROUTE),
            },
            {
                path: 'ecole/notes',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['NOTES_GERER'] },
                loadChildren: () =>
                    import('./ecole/notes/notes.routes').then((m) => m.NOTES_ROUTE),
            },
            {
                path: 'ecole/bulletins',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['NOTES_VOIR'] },
                loadChildren: () =>
                    import('./ecole/bulletins/bulletins.routes').then((m) => m.BULLETINS_ROUTE),
            },
            {
                path: 'ecole/classes',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['CLASSES_GERER', 'CLASSES_REPARTIR'] },
                loadChildren: () =>
                    import('./ecole/classes/classes.routes').then((m) => m.CLASSES_ROUTE),
            },
            {
                path: 'ecole/niveaux',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['CLASSES_GERER'] },
                loadChildren: () =>
                    import('./ecole/niveaux/niveaux.routes').then((m) => m.NIVEAUX_ROUTE),
            },
            {
                path: 'ecole/vitrine',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['VITRINE'] },
                loadChildren: () =>
                    import('./ecole/vitrine/vitrine.routes').then((m) => m.VITRINE_ROUTE),
            },
            {
                path: 'ecole/filieres',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['CLASSES_GERER'] },
                loadChildren: () =>
                    import('./ecole/filieres/filieres.routes').then((m) => m.FILIERES_ROUTE),
            },
            {
                path: 'ecole/affectations-enseignants',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ENSEIGNANTS_VOIR'] },
                loadChildren: () =>
                    import('./ecole/affectations-enseignants/affectations-enseignants.routes').then((m) => m.AFFECTATIONS_ENSEIGNANTS_ROUTE),
            },
            {
                path: 'ecole/matieres',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['CLASSES_GERER'] },
                loadChildren: () =>
                    import('./ecole/matieres/matieres.routes').then((m) => m.MATIERES_ROUTE),
            },
            {
                path: 'ecole/enseignants',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ENSEIGNANTS_VOIR'] },
                loadChildren: () =>
                    import('./ecole/enseignants/enseignants.routes').then((m) => m.ENSEIGNANTS_ROUTE),
            },
            {
                path: 'ecole/salles',
                canActivate: [RoleGuard],
                data: { roles: STAFF_SANS_ENSEIGNANT, droits: ['EDT_GERER'] },
                loadChildren: () =>
                    import('./ecole/salles/salles.routes').then((m) => m.SALLES_ROUTE),
            },
            {
                path: 'ecole/emploi-du-temps',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['EDT_VOIR'] },
                loadChildren: () =>
                    import('./ecole/emploi-du-temps/emploi-du-temps.routes').then((m) => m.EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'ecole/appel',
                canActivate: [RoleGuard],
                data: { roles: STAFF, droits: ['ABSENCES_GERER'] },
                loadChildren: () =>
                    import('./ecole/appel/appel.routes').then((m) => m.APPEL_ROUTE),
            },
            {
                path: 'ecole/utilisateurs',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadChildren: () =>
                    import('./ecole/utilisateurs/utilisateurs.routes').then((m) => m.UTILISATEURS_ROUTE),
            },
            {
                path: 'ecole/droits',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadComponent: () => import('./ecole/droits/droits-ecole.component').then((m) => m.DroitsEcoleComponent),
            },
            {
                path: 'ecole/donnees',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadChildren: () => import('./ecole/donnees/donnees.routes').then((m) => m.DONNEES_ECOLE_ROUTE),
            },
            {
                path: 'ecole/automatismes',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadComponent: () => import('./ecole/automatismes/automatismes.component').then((m) => m.AutomatismesComponent),
            },
            // Mêmes écrans que l'université, sur les comptes de l'école.
            {
                path: 'ecole/securite',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadComponent: () => import('./universite/securite/securite.component').then((m) => m.SecuriteComponent),
            },
            {
                path: 'ecole/sessions',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadComponent: () => import('./universite/securite/sessions.component').then((m) => m.SessionsComponent),
            },
            {
                path: 'ecole/journal',
                canActivate: [RoleGuard],
                data: { roles: [Role.ADMINISTRATEUR] },
                loadComponent: () => import('./universite/securite/journal.component').then((m) => m.JournalComponent),
            },
            {
                path: 'ecole/sauvegardes',
                canActivate: [RoleGuard],
                data: { roles: [Role.SUPER_ADMIN] },
                loadChildren: () =>
                    import('./ecole/sauvegardes/sauvegarde-list.routes').then((m) => m.SAUVEGARDES_ROUTE),
            },
            {
                path: 'plateforme/dashboard',
                canActivate: [RoleGuard],
                data: { roles: [Role.SUPER_ADMIN] },
                loadChildren: () =>
                    import('./plateforme/dashboard/dashboard.routes').then((m) => m.PLATEFORME_DASHBOARD_ROUTE),
            },
            {
                path: 'plateforme/etablissements',
                canActivate: [RoleGuard],
                data: { roles: [Role.SUPER_ADMIN] },
                loadChildren: () =>
                    import('./plateforme/etablissements/etablissements.routes').then((m) => m.PLATEFORME_ETABLISSEMENTS_ROUTE),
            },
            {
                path: 'plateforme/universites',
                canActivate: [RoleGuard],
                data: { roles: [Role.SUPER_ADMIN] },
                loadComponent: () =>
                    import('./universite/plateforme/universites.component').then((m) => m.UniversitesPlateformeComponent),
            },
            {
                path: 'plateforme/audit',
                canActivate: [RoleGuard],
                data: { roles: [Role.SUPER_ADMIN] },
                loadChildren: () =>
                    import('./plateforme/audit/audit.routes').then((m) => m.PLATEFORME_AUDIT_ROUTE),
            },
        ],
    },
    {
        path: 'authentication',
        component: AuthLayoutComponent,
        loadChildren: () =>
            import('./authentication/auth.routes').then((m) => m.AUTH_ROUTE),
    },
    {
        // Site vitrine public d'un établissement - aucune authentification, hors MainLayoutComponent
        // (pas de sidebar/en-tête applicatif) - cf. VitrinePubliqueController (backend).
        path: 'vitrine/:etablissementId',
        loadChildren: () =>
            import('./vitrine-publique/vitrine-publique.routes').then((m) => m.VITRINE_PUBLIQUE_ROUTE),
    },
    {
        // Préinscription d'un élève par sa famille - aucune authentification, comme le site vitrine.
        path: 'preinscription/:ecole',
        loadComponent: () =>
            import('./ecole/preinscription-publique/preinscription-publique.component').then((m) => m.PreinscriptionPubliqueComponent),
    },
    {
        // Dépôt et suivi d'une candidature à l'université - aucune authentification, comme le site vitrine.
        path: 'candidature/:universite',
        loadComponent: () =>
            import('./universite/candidature-en-ligne/candidature-en-ligne.component').then((m) => m.CandidatureEnLigneComponent),
    },
    {
        // Réinscription d'un étudiant déjà connu, avec son matricule et un code remis par la scolarité.
        path: 'reinscription/:universite',
        loadComponent: () =>
            import('./universite/reinscription-en-ligne/reinscription-en-ligne.component').then((m) => m.ReinscriptionEnLigneComponent),
    },
    {
        // Contrôle d'une carte d'étudiant : page ouverte par son QR code.
        path: 'carte/:code',
        loadComponent: () =>
            import('./universite/carte-publique/carte-publique.component').then((m) => m.CartePubliqueComponent),
    },
    {
        // Contrôle d'une carte d'élève : page ouverte par son QR code.
        path: 'controle-carte/:code',
        loadComponent: () => import('./controle-carte/controle-carte.component').then((m) => m.ControleCarteComponent),
    },
    {
        // Vérification d'un reçu d'école : page ouverte par son QR code.
        path: 'verifier-recu/:code',
        loadComponent: () => import('./verifier-recu/verifier-recu.component').then((m) => m.VerifierRecuComponent),
    },
    {
        // Bulletin d'école reçu par un lien personnel et un code.
        path: 'bulletin/:jeton',
        loadComponent: () => import('./bulletin-recu/bulletin-recu.component').then((m) => m.BulletinRecuComponent),
    },
    {
        // Vérification d'un certificat, d'une attestation ou d'un bulletin d'école : page ouverte par son QR code.
        path: 'verifier-document/:code',
        loadComponent: () => import('./verifier-document/verifier-document.component').then((m) => m.VerifierDocumentComponent),
    },
    {
        // Vérification d'un relevé de notes : page ouverte par son QR code.
        path: 'releve/:code',
        loadComponent: () =>
            import('./universite/releve-public/releve-public.component').then((m) => m.RelevePublicComponent),
    },
    {
        // Vérification d'un reçu de paiement par son QR code.
        path: 'recu/:code',
        loadComponent: () =>
            import('./universite/finances/recu-public.component').then((m) => m.RecuPublicComponent),
    },
    {
        // Vérification d'une attestation ou d'un diplôme par son QR code.
        path: 'document/:code',
        loadComponent: () =>
            import('./universite/document-public/document-public.component').then((m) => m.DocumentPublicComponent),
    },
    {
        // La même, avec le numéro du document et le nom de son titulaire.
        path: 'verifier/:universite',
        loadComponent: () =>
            import('./universite/document-public/document-public.component').then((m) => m.DocumentPublicComponent),
    },
    {
        // Ce que l'université fait des données personnelles.
        path: 'donnees-personnelles/:universite',
        loadComponent: () =>
            import('./universite/confidentialite/confidentialite.component').then((m) => m.ConfidentialiteComponent),
    },
    {
        // Même information pour une école.
        path: 'donnees-ecole/:ecole',
        loadComponent: () => import('./donnees-ecole/donnees-ecole.component').then((m) => m.DonneesEcoleComponent),
    },
    { path: '**', component: Page404Component },
];

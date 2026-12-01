import { Route } from '@angular/router';
import { MainLayoutComponent } from './layout/app-layout/main-layout/main-layout.component';
import { AuthGuard } from './core/guard/auth.guard';
import { AuthLayoutComponent } from './layout/app-layout/auth-layout/auth-layout.component';
import { Page404Component } from './authentication/page404/page404.component';

export const APP_ROUTE: Route[] = [
    {
        path: '',
        component: MainLayoutComponent,
        canActivate: [AuthGuard],
        children: [
            { path: '', redirectTo: '/authentication/signin', pathMatch: 'full' },
            {
                path: 'dashboard',
                loadChildren: () =>
                    import('./dashboard/dashboard.routes').then((m) => m.DASHBOARD_ROUTE),
            },
            {
                path: 'espace-enseignant/tableau-de-bord',
                loadChildren: () =>
                    import('./espace-enseignant/tableau-de-bord/tableau-de-bord-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_TABLEAU_DE_BORD_ROUTE),
            },
            {
                path: 'espace-enseignant/emploi-du-temps',
                loadChildren: () =>
                    import('./espace-enseignant/emploi-du-temps/emploi-du-temps-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'espace-enseignant/devoirs',
                loadChildren: () =>
                    import('./espace-enseignant/devoirs/devoirs-enseignant.routes').then((m) => m.ESPACE_ENSEIGNANT_DEVOIRS_ROUTE),
            },
            {
                path: 'espace-eleve/devoirs',
                loadChildren: () =>
                    import('./espace-eleve/devoirs/devoirs-eleve.routes').then((m) => m.ESPACE_ELEVE_DEVOIRS_ROUTE),
            },
            {
                path: 'espace-enseignant/mes-cours/:id',
                loadChildren: () =>
                    import('./espace-enseignant/mes-cours/detail/mes-cours-detail.routes').then((m) => m.ESPACE_ENSEIGNANT_MES_COURS_DETAIL_ROUTE),
            },
            {
                path: 'espace-enseignant/mes-cours',
                loadChildren: () =>
                    import('./espace-enseignant/mes-cours/liste/mes-cours-liste.routes').then((m) => m.ESPACE_ENSEIGNANT_MES_COURS_ROUTE),
            },
            {
                path: 'espace-eleve/dossier',
                loadChildren: () =>
                    import('./espace-eleve/dossier/dossier.routes').then((m) => m.ESPACE_ELEVE_DOSSIER_ROUTE),
            },
            {
                path: 'espace-eleve/emploi-du-temps',
                loadChildren: () =>
                    import('./espace-eleve/emploi-du-temps/emploi-du-temps-eleve.routes').then((m) => m.ESPACE_ELEVE_EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'espace-eleve/bulletins',
                loadChildren: () =>
                    import('./espace-eleve/bulletins/bulletins-eleve.routes').then((m) => m.ESPACE_ELEVE_BULLETINS_ROUTE),
            },
            {
                path: 'espace-eleve/cours',
                loadChildren: () =>
                    import('./espace-eleve/cours/cours.routes').then((m) => m.ESPACE_ELEVE_COURS_ROUTE),
            },
            {
                path: 'espace-eleve/fil',
                loadChildren: () =>
                    import('./espace-eleve/fil/fil.routes').then((m) => m.ESPACE_ELEVE_FIL_ROUTE),
            },
            {
                path: 'espace-eleve/absences',
                loadChildren: () =>
                    import('./espace-eleve/absences/absences.routes').then((m) => m.ESPACE_ELEVE_ABSENCES_ROUTE),
            },
            {
                path: 'ecole/annees-scolaires',
                loadChildren: () =>
                    import('./ecole/annees-scolaires/annees-scolaires.routes').then((m) => m.ANNEES_SCOLAIRES_ROUTE),
            },
            {
                path: 'ecole/eleves',
                loadChildren: () =>
                    import('./ecole/eleves/eleves.routes').then((m) => m.ELEVES_ROUTE),
            },
            {
                path: 'ecole/inscriptions',
                loadChildren: () =>
                    import('./ecole/inscriptions/inscriptions.routes').then((m) => m.INSCRIPTIONS_ROUTE),
            },
            {
                path: 'ecole/tuteurs',
                loadChildren: () =>
                    import('./ecole/tuteurs/tuteurs.routes').then((m) => m.TUTEURS_ROUTE),
            },
            {
                path: 'ecole/cartes-eleves',
                loadChildren: () =>
                    import('./ecole/cartes-eleves/cartes-eleves.routes').then((m) => m.CARTES_ELEVES_ROUTE),
            },
            {
                path: 'ecole/absences',
                loadChildren: () =>
                    import('./ecole/absences/absences.routes').then((m) => m.ABSENCES_ROUTE),
            },
            {
                path: 'ecole/decisions-fin-annee',
                loadChildren: () =>
                    import('./ecole/decisions-fin-annee/decisions-fin-annee.routes').then((m) => m.DECISIONS_FIN_ANNEE_ROUTE),
            },
            {
                path: 'ecole/sorties-eleves',
                loadChildren: () =>
                    import('./ecole/sorties-eleves/sorties-eleves.routes').then((m) => m.SORTIES_ELEVES_ROUTE),
            },
            {
                path: 'ecole/evaluations',
                loadChildren: () =>
                    import('./ecole/evaluations/evaluations.routes').then((m) => m.EVALUATIONS_ROUTE),
            },
            {
                path: 'ecole/notes',
                loadChildren: () =>
                    import('./ecole/notes/notes.routes').then((m) => m.NOTES_ROUTE),
            },
            {
                path: 'ecole/bulletins',
                loadChildren: () =>
                    import('./ecole/bulletins/bulletins.routes').then((m) => m.BULLETINS_ROUTE),
            },
            {
                path: 'ecole/classes',
                loadChildren: () =>
                    import('./ecole/classes/classes.routes').then((m) => m.CLASSES_ROUTE),
            },
            {
                path: 'ecole/niveaux',
                loadChildren: () =>
                    import('./ecole/niveaux/niveaux.routes').then((m) => m.NIVEAUX_ROUTE),
            },
            {
                path: 'ecole/filieres',
                loadChildren: () =>
                    import('./ecole/filieres/filieres.routes').then((m) => m.FILIERES_ROUTE),
            },
            {
                path: 'ecole/affectations-enseignants',
                loadChildren: () =>
                    import('./ecole/affectations-enseignants/affectations-enseignants.routes').then((m) => m.AFFECTATIONS_ENSEIGNANTS_ROUTE),
            },
            {
                path: 'ecole/matieres',
                loadChildren: () =>
                    import('./ecole/matieres/matieres.routes').then((m) => m.MATIERES_ROUTE),
            },
            {
                path: 'ecole/enseignants',
                loadChildren: () =>
                    import('./ecole/enseignants/enseignants.routes').then((m) => m.ENSEIGNANTS_ROUTE),
            },
            {
                path: 'ecole/salles',
                loadChildren: () =>
                    import('./ecole/salles/salles.routes').then((m) => m.SALLES_ROUTE),
            },
            {
                path: 'ecole/emploi-du-temps',
                loadChildren: () =>
                    import('./ecole/emploi-du-temps/emploi-du-temps.routes').then((m) => m.EMPLOI_DU_TEMPS_ROUTE),
            },
            {
                path: 'ecole/appel',
                loadChildren: () =>
                    import('./ecole/appel/appel.routes').then((m) => m.APPEL_ROUTE),
            },
            {
                path: 'ecole/utilisateurs',
                loadChildren: () =>
                    import('./ecole/utilisateurs/utilisateurs.routes').then((m) => m.UTILISATEURS_ROUTE),
            },
            {
                path: 'advance-table',
                loadChildren: () =>
                    import('./advance-table/advance-table.routes').then(
                        (m) => m.ADVANCE_TABLE_ROUTE
                    ),
            },
            {
                path: 'advanced',
                loadChildren: () =>
                    import('./advanced-component/advanced-component.routes').then(
                        (m) => m.ADVANCE_COMPONENT_ROUTE
                    ),
            },
            {
                path: 'calendar',
                loadChildren: () =>
                    import('./calendar/calendar.routes').then((m) => m.CALENDAR_ROUTE),
            },
            {
                path: 'email',
                loadChildren: () =>
                    import('./email/email.routes').then((m) => m.EMAIL_ROUTE),
            },
            {
                path: 'apps',
                loadChildren: () =>
                    import('./apps/apps.routes').then((m) => m.APPS_ROUTE),
            },
            {
                path: 'widget',
                loadChildren: () =>
                    import('./widget/widget.routes').then((m) => m.WIDGET_ROUTE),
            },
            {
                path: 'ui',
                loadChildren: () => import('./ui/ui.routes').then((m) => m.UI_ROUTE),
            },
            {
                path: 'forms',
                loadChildren: () =>
                    import('./forms/forms.routes').then((m) => m.FORMS_ROUTE),
            },

            {
                path: 'charts',
                loadChildren: () =>
                    import('./charts/charts.routes').then((m) => m.CHART_ROUTE),
            },
            {
                path: 'icons',
                loadChildren: () =>
                    import('./icons/icons.routes').then((m) => m.ICONS_ROUTE),
            },
            {
                path: 'extra-pages',
                loadChildren: () =>
                    import('./extra-pages/extra-pages.routes').then(
                        (m) => m.EXTRA_PAGES_ROUTE
                    ),
            },
            {
                path: 'maps',
                loadChildren: () =>
                    import('./maps/maps.routes').then((m) => m.MAPS_ROUTE),
            },
            {
                path: 'multilevel',
                loadChildren: () =>
                    import('./multilevel/multilevel.routes').then(
                        (m) => m.MULTILEVEL_ROUTE
                    ),
            },
            {
                path: 'tables',
                loadChildren: () =>
                    import('./tables/tables.routes').then((m) => m.TABLES_ROUTE),
            },
            {
                path: 'data-tables',
                loadChildren: () =>
                    import('./data-tables/data-tables.routes').then(
                        (m) => m.DATATABLE_ROUTE
                    ),
            },
        ],
    },
    {
        path: 'authentication',
        component: AuthLayoutComponent,
        loadChildren: () =>
            import('./authentication/auth.routes').then((m) => m.AUTH_ROUTE),
    },
    { path: '**', component: Page404Component },
];

import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EtablissementDto, EtablissementService } from '@core';
import { VitrineConfigComponent } from './config/vitrine-config.component';
import { CampusTabComponent } from './campus-tab/campus-tab.component';
import { ChiffreCleTabComponent } from './chiffre-cle-tab/chiffre-cle-tab.component';
import { MembreEquipeTabComponent } from './membre-equipe-tab/membre-equipe-tab.component';
import { TemoignageTabComponent } from './temoignage-tab/temoignage-tab.component';
import { PartenaireTabComponent } from './partenaire-tab/partenaire-tab.component';
import { TexteListeTabComponent } from './texte-liste-tab/texte-liste-tab.component';

type Onglet =
  | 'textes'
  | 'photos'
  | 'formations'
  | 'atouts'
  | 'chiffres-cles'
  | 'equipe'
  | 'temoignages'
  | 'partenaires'
  | 'campus';

interface EntreeMenu {
  id: Onglet;
  libelle: string;
  aide: string;
  icone: string;
}

/**
 * Site vitrine public : en-tête (statut + adresse publique) puis menu latéral par section
 * de la page publique. ADMIN+SECRETARIAT, cf. SecurityConfig /api/etablissement/*\/vitrine et /api/vitrine/**.
 */
@Component({
  selector: 'app-vitrine',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    FeatherModule,
    VitrineConfigComponent,
    CampusTabComponent,
    ChiffreCleTabComponent,
    MembreEquipeTabComponent,
    TemoignageTabComponent,
    PartenaireTabComponent,
    TexteListeTabComponent,
  ],
  templateUrl: './vitrine.component.html',
  styleUrls: ['./vitrine-admin.scss'],
})
export class VitrineComponent implements OnInit {
  /** Menu calqué sur l'ordre des sections de la page publique. */
  readonly groupes: { titre: string; entrees: EntreeMenu[] }[] = [
    {
      titre: 'Général',
      entrees: [
        { id: 'textes', libelle: 'Textes & couleurs', aide: 'Accueil, présentation, réseaux', icone: 'type' },
        { id: 'photos', libelle: 'Photos', aide: "Diaporama d'accueil et illustrations", icone: 'image' },
      ],
    },
    {
      titre: 'Sections de la page',
      entrees: [
        { id: 'formations', libelle: 'Formations', aide: 'Cursus proposés', icone: 'book-open' },
        { id: 'atouts', libelle: 'Pourquoi nous choisir', aide: 'Vos points forts', icone: 'award' },
        { id: 'chiffres-cles', libelle: 'Chiffres clés', aide: 'Bande de statistiques', icone: 'bar-chart-2' },
        { id: 'equipe', libelle: 'Équipe de direction', aide: 'Portraits et fonctions', icone: 'users' },
        { id: 'temoignages', libelle: 'Témoignages', aide: 'Avis des lauréats', icone: 'message-circle' },
        { id: 'partenaires', libelle: 'Partenaires', aide: 'Logos qui défilent', icone: 'briefcase' },
      ],
    },
    {
      titre: 'Contact',
      entrees: [{ id: 'campus', libelle: 'Nos sites', aide: 'Campus et adresses', icone: 'map-pin' }],
    },
  ];

  ongletActif: Onglet = 'textes';
  etablissement: EtablissementDto | null = null;
  lienCopie = false;

  constructor(private etablissementService: EtablissementService) {}

  ngOnInit(): void {
    this.etablissementService.getConfiguration().subscribe({
      next: (etab) => (this.etablissement = etab),
      error: () => (this.etablissement = null),
    });
  }

  verOnglet(onglet: Onglet): void {
    this.ongletActif = onglet;
  }

  /** Remonté par l'onglet "Textes & couleurs" après enregistrement (statut actif/inactif à jour). */
  surEtablissementModifie(etab: EtablissementDto): void {
    this.etablissement = etab;
  }

  /** Adresse de la page publique, avec le nom de l'établissement (ex. /vitrine/intec-sup) plutôt
   * que son identifiant. L'application utilise HashLocationStrategy (app.config.ts), d'où le "#/". */
  get urlPublique(): string {
    return this.etablissement ? `${window.location.origin}/#/vitrine/${this.slug(this.etablissement.nom)}` : '';
  }

  /** Doit rester identique à VitrinePubliqueController.slugifier() côté backend. */
  private slug(texte: string): string {
    return (texte ?? '')
      .normalize('NFD')
      .replace(/\p{M}/gu, '')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/(^-+|-+$)/g, '');
  }

  copierLien(): void {
    navigator.clipboard?.writeText(this.urlPublique).then(() => {
      this.lienCopie = true;
      setTimeout(() => (this.lienCopie = false), 2000);
    });
  }
}

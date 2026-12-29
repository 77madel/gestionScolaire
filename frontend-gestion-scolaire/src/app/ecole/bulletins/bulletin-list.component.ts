import { Component, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireService,
  AuthService,
  BulletinDto,
  BulletinGenerationNiveauResultatDto,
  BulletinMatiereDto,
  BulletinMatiereService,
  BulletinService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  EtablissementDto,
  EtablissementService,
  InscriptionService,
  MatiereDto,
  MatiereService,
  NiveauDto,
  NiveauService,
  PeriodeDto,
  PeriodeService,
  PositionChampMaquette,
  PositionTableauMaquette,
  Role,
  SiDroitEcoleDirective,
} from '@core';
import Swal from 'sweetalert2';

interface ChampMaquette extends PositionChampMaquette {
  actif: boolean;
}

interface TableauMaquette extends PositionTableauMaquette {
  actif: boolean;
}

function champVide(taille = 10): ChampMaquette {
  return { actif: false, x: 0, y: 0, taille };
}

@Component({
  selector: 'app-bulletin-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, FormsModule, RouterLink, FeatherModule],
  templateUrl: './bulletin-list.component.html',
  styleUrls: ['./bulletin-list.component.scss'],
})
export class BulletinListComponent implements OnInit {
  ongletActif: 'bulletins' | 'niveau' | 'parametrage' = 'bulletins';

  classes: ClasseDto[] = [];
  niveaux: NiveauDto[] = [];
  periodes: PeriodeDto[] = [];
  matieres: MatiereDto[] = [];

  // Génération en lot par niveau entier (toutes les classes du niveau) - cf. NOT-08.
  niveauId = '';
  periodeNiveauId = '';
  generationNiveauEnCours = false;
  resultatsNiveau: BulletinGenerationNiveauResultatDto[] = [];

  classeId = '';
  periodeId = '';
  bulletins: BulletinDto[] = [];
  elevesParId: Record<string, EleveDto> = {};

  bulletinDetailId: string | null = null;
  lignesDetail: BulletinMatiereDto[] = [];
  chargementDetail = false;

  /** Saisie des appréciations - cf. NOT-04 (par matière : enseignant affecté ; générale : professeur principal). */
  appreciationMatiereEnCours: string | null = null;
  appreciationGeneraleEnCours: string | null = null;

  // Génération d'un nouveau bulletin (un élève à la fois)
  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  generationEnCours = false;

  // Génération en masse pour toute la classe
  generationMasseEnCours = false;

  chargementFiltres = true;
  chargementBulletins = false;
  erreur = '';

  // --- Paramétrage du calcul des bulletins ---
  etablissement: EtablissementDto | null = null;
  chargementReglages = false;
  enregistrementReglages = false;
  reglagesErreur = '';
  reglagesSucces = false;

  // --- Maquette PDF personnalisée du bulletin ---
  maquetteFichier: File | null = null;
  televersementMaquetteEnCours = false;
  maquette: {
    eleveNomPrenom: ChampMaquette;
    eleveMatricule: ChampMaquette;
    classe: ChampMaquette;
    periode: ChampMaquette;
    moyenneGenerale: ChampMaquette;
    rang: ChampMaquette;
    tauxAssiduite: ChampMaquette;
    noteConduite: ChampMaquette;
    decisionConseil: ChampMaquette;
    appreciationGenerale: ChampMaquette;
    tableMatieres: TableauMaquette;
  } = {
    eleveNomPrenom: champVide(10),
    eleveMatricule: champVide(10),
    classe: champVide(10),
    periode: champVide(10),
    moyenneGenerale: champVide(12),
    rang: champVide(10),
    tauxAssiduite: champVide(10),
    noteConduite: champVide(10),
    decisionConseil: champVide(10),
    appreciationGenerale: champVide(9),
    tableMatieres: { actif: false, x: 60, yDepart: 600, hauteurLigne: 16, colMoyenneX: 300, colCoefficientX: 360, colAppreciationX: 400 },
  };

  /** Seule la direction publie, corrige ou supprime un bulletin. */
  readonly direction: boolean;

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private periodeService: PeriodeService,
    private matiereService: MatiereService,
    private inscriptionService: InscriptionService,
    private eleveService: EleveService,
    private bulletinService: BulletinService,
    private bulletinMatiereService: BulletinMatiereService,
    private etablissementService: EtablissementService,
    authService: AuthService
  ) {
    this.direction = authService.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });
    // Chargé dès le départ pour piloter l'affichage des colonnes Rang/Assiduité dans le tableau.
    this.chargerReglages();

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => (this.classes = page.content),
        });
        this.periodeService.findByAnneeScolaire(annee.id).subscribe({
          next: (p) => {
            this.periodes = p;
            this.chargementFiltres = false;
          },
        });
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementFiltres = false;
      },
    });
  }

  verOnglet(onglet: 'bulletins' | 'niveau' | 'parametrage'): void {
    this.ongletActif = onglet;
    if (onglet === 'parametrage' && !this.etablissement) {
      this.chargerReglages();
    }
  }

  chargerReglages(): void {
    this.chargementReglages = true;
    this.reglagesErreur = '';
    this.etablissementService.getConfiguration().subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.chargerMaquetteDepuisEtablissement();
        this.chargementReglages = false;
      },
      error: () => {
        this.reglagesErreur = "Impossible de charger la configuration de l'établissement.";
        this.chargementReglages = false;
      },
    });
  }

  enregistrerReglages(): void {
    if (!this.etablissement) return;
    this.etablissement.bulletinMaquettePositions = this.construireMaquettePositionsJson();
    this.enregistrementReglages = true;
    this.reglagesErreur = '';
    this.reglagesSucces = false;
    this.etablissementService.update(this.etablissement.id, this.etablissement).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.enregistrementReglages = false;
        this.reglagesSucces = true;
      },
      error: (err) => {
        this.enregistrementReglages = false;
        this.reglagesErreur = err?.message || "Échec de l'enregistrement du paramétrage.";
      },
    });
  }

  private chargerMaquetteDepuisEtablissement(): void {
    const json = this.etablissement?.bulletinMaquettePositions;
    if (!json) return;
    try {
      const config = JSON.parse(json);
      (['eleveNomPrenom', 'eleveMatricule', 'classe', 'periode', 'moyenneGenerale', 'rang',
        'tauxAssiduite', 'noteConduite', 'decisionConseil', 'appreciationGenerale'] as const
      ).forEach((cle) => {
        if (config[cle]) {
          this.maquette[cle] = { actif: true, x: config[cle].x, y: config[cle].y, taille: config[cle].taille };
        }
      });
      if (config.tableMatieres) {
        this.maquette.tableMatieres = { actif: true, ...config.tableMatieres };
      }
    } catch {
      // JSON invalide ou absent : on garde les valeurs par défaut du formulaire.
    }
  }

  private construireMaquettePositionsJson(): string {
    const config: Record<string, unknown> = {};
    (['eleveNomPrenom', 'eleveMatricule', 'classe', 'periode', 'moyenneGenerale', 'rang',
      'tauxAssiduite', 'noteConduite', 'decisionConseil', 'appreciationGenerale'] as const
    ).forEach((cle) => {
      const champ = this.maquette[cle];
      if (champ.actif) {
        config[cle] = { x: champ.x, y: champ.y, taille: champ.taille };
      }
    });
    if (this.maquette.tableMatieres.actif) {
      const { actif, ...position } = this.maquette.tableMatieres;
      config['tableMatieres'] = position;
    }
    return JSON.stringify(config);
  }

  maquetteFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.maquetteFichier = input.files?.[0] ?? null;
  }

  televerserMaquette(): void {
    if (!this.maquetteFichier || !this.etablissement) return;
    this.televersementMaquetteEnCours = true;
    this.etablissementService.uploaderMaquetteBulletin(this.etablissement.id, this.maquetteFichier).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.televersementMaquetteEnCours = false;
        this.maquetteFichier = null;
        Swal.fire({ icon: 'success', title: 'Maquette chargée', text: 'Les prochains bulletins générés utiliseront cette maquette.' });
      },
      error: (err) => {
        this.televersementMaquetteEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'Le chargement de la maquette a échoué.' });
      },
    });
  }

  voirMaquette(): void {
    if (!this.etablissement) return;
    this.etablissementService.obtenirMaquetteBulletin(this.etablissement.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        Swal.fire({
          title: 'Maquette actuelle du bulletin',
          html: `<iframe src="${url}" style="width:100%;height:65vh;border:0"></iframe>`,
          width: 640,
          confirmButtonText: 'Fermer',
          didClose: () => window.URL.revokeObjectURL(url),
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "Aucune maquette n'a encore été chargée." }),
    });
  }

  changerFiltres(): void {
    this.bulletinDetailId = null;
    if (this.classeId && this.periodeId) {
      this.charger();
    } else {
      this.bulletins = [];
    }
  }

  charger(): void {
    this.chargementBulletins = true;
    this.bulletinService.classement(this.classeId, this.periodeId).subscribe({
      next: (b) => {
        this.bulletins = b;
        this.chargerElevesManquants();
        this.chargementBulletins = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger le classement.';
        this.chargementBulletins = false;
      },
    });
  }

  private chargerElevesManquants(): void {
    const ids = [...new Set(this.bulletins.map((b) => b.eleveId))].filter((id) => !this.elevesParId[id]);
    ids.forEach((id) => {
      this.eleveService.findById(id).subscribe({ next: (eleve) => (this.elevesParId[id] = eleve) });
    });
  }

  nomEleve(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    return eleve ? `${eleve.prenom} ${eleve.nom} (${eleve.matricule})` : '...';
  }

  initiales(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    return eleve ? `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase() : '...';
  }

  initialesEleve(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '-';
  }

  voirDetail(bulletin: BulletinDto): void {
    if (this.bulletinDetailId === bulletin.id) {
      this.bulletinDetailId = null;
      return;
    }
    this.bulletinDetailId = bulletin.id;
    this.chargementDetail = true;
    this.bulletinMatiereService.findByBulletin(bulletin.id).subscribe({
      next: (lignes) => {
        this.lignesDetail = lignes;
        this.chargementDetail = false;
      },
      error: () => (this.chargementDetail = false),
    });
  }

  enregistrerAppreciationMatiere(ligne: BulletinMatiereDto): void {
    this.appreciationMatiereEnCours = ligne.id;
    this.bulletinMatiereService.saisirAppreciation(ligne.id, ligne.appreciationMatiere || '').subscribe({
      next: () => {
        this.appreciationMatiereEnCours = null;
        Swal.fire({ icon: 'success', title: 'Appréciation enregistrée', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        this.appreciationMatiereEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Échec de l'enregistrement de l'appréciation." });
      },
    });
  }

  enregistrerAppreciationGenerale(bulletin: BulletinDto): void {
    this.appreciationGeneraleEnCours = bulletin.id;
    this.bulletinService.saisirAppreciationGenerale(bulletin.id, bulletin.appreciationGenerale || '').subscribe({
      next: () => {
        this.appreciationGeneraleEnCours = null;
        Swal.fire({ icon: 'success', title: 'Appréciation enregistrée', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        this.appreciationGeneraleEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Échec de l'enregistrement de l'appréciation." });
      },
    });
  }

  publier(bulletin: BulletinDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Publier ce bulletin ?',
      text: 'Il ne pourra plus être modifié directement ensuite.',
      showCancelButton: true,
      confirmButtonText: 'Publier',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.bulletinService.publier(bulletin.id).subscribe({
        next: () => this.charger(),
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La publication a échoué.' }),
      });
    });
  }

  nouvelleVersion(bulletin: BulletinDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Créer une nouvelle version corrigée de ce bulletin ?',
      showCancelButton: true,
      confirmButtonText: 'Créer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.bulletinService.nouvelleVersion(bulletin.id).subscribe({
        next: () => this.charger(),
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La création de la nouvelle version a échoué.' }),
      });
    });
  }

  telecharger(bulletin: BulletinDto): void {
    const eleve = this.elevesParId[bulletin.eleveId];
    this.bulletinService.telecharger(bulletin.id, `bulletin-${eleve?.matricule ?? bulletin.id}.pdf`);
  }

  supprimer(bulletin: BulletinDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer ce bulletin ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.bulletinService.delete(bulletin.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => (this.resultatsEleves = page.content),
    });
  }

  genererPourClasse(): void {
    if (!this.classeId || !this.periodeId) return;
    const classe = this.classes.find((c) => c.id === this.classeId);

    Swal.fire({
      icon: 'warning',
      title: `Générer les bulletins de la classe ${classe?.nom ?? ''} ?`,
      text: "Un bulletin sera créé pour chaque élève validé qui n'en a pas encore pour cette période.",
      showCancelButton: true,
      confirmButtonText: 'Générer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.generationMasseEnCours = true;
      this.bulletinService.genererPourClasse(this.classeId, this.periodeId).subscribe({
        next: (bulletins) => {
          this.generationMasseEnCours = false;
          this.charger();
          Swal.fire({ icon: 'success', title: 'Bulletins générés', text: `${bulletins.length} bulletin(s) créé(s).` });
        },
        error: (err) => {
          this.generationMasseEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La génération a échoué.' });
        },
      });
    });
  }

  genererPourNiveau(): void {
    if (!this.niveauId || !this.periodeNiveauId) return;
    const niveau = this.niveaux.find((n) => n.id === this.niveauId);

    Swal.fire({
      icon: 'warning',
      title: `Générer les bulletins du niveau ${niveau?.libelle ?? ''} ?`,
      text: 'Toutes les classes de ce niveau seront traitées ; une classe en échec n\'empêche pas les autres.',
      showCancelButton: true,
      confirmButtonText: 'Générer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.generationNiveauEnCours = true;
      this.resultatsNiveau = [];
      this.bulletinService.genererPourNiveau(this.niveauId, this.periodeNiveauId).subscribe({
        next: (resultats) => {
          this.generationNiveauEnCours = false;
          this.resultatsNiveau = resultats;
        },
        error: (err) => {
          this.generationNiveauEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La génération a échoué.' });
        },
      });
    });
  }

  genererPour(eleve: EleveDto): void {
    this.generationEnCours = true;
    this.bulletinService.generer(eleve.id, this.classeId, this.periodeId).subscribe({
      next: () => {
        this.generationEnCours = false;
        this.rechercheEleve = '';
        this.resultatsEleves = [];
        this.charger();
        Swal.fire({ icon: 'success', title: 'Bulletin généré', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.generationEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La génération a échoué.' });
      },
    });
  }
}

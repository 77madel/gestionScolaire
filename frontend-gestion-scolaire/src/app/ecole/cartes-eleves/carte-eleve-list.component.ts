import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { catchError, finalize, forkJoin, map, of, switchMap, tap } from 'rxjs';
import * as QRCode from 'qrcode';
import Swal from 'sweetalert2';
import {
  AnneeScolaireService,
  CarteEleveDto,
  CarteEleveService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  estAdmis,
  EtablissementDto,
  EtablissementService,
  InscriptionService,
  NiveauDto,
  NiveauService,
  SiDroitEcoleDirective,
  StatutCarte,
} from '@core';
import { CarteEleveParametrageComponent } from './parametrage/carte-eleve-parametrage.component';

/** Une carte à afficher : l'élève, sa classe et sa carte active (si elle existe). */
export interface CarteAffichee {
  eleve: EleveDto;
  classe: ClasseDto | null;
  niveau: NiveauDto | null;
  carte: CarteEleveDto | null;
  qrDataUrl: string | null;
  photoDataUrl: string | null;
}

@Component({
  selector: 'app-carte-eleve-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, CommonModule, FormsModule, RouterLink, FeatherModule, CarteEleveParametrageComponent],
  templateUrl: './carte-eleve-list.component.html',
  styleUrls: ['./carte-eleve-list.component.scss'],
})
export class CarteEleveListComponent implements OnInit, OnDestroy {
  ongletActif: 'cartes' | 'parametrage' = 'cartes';

  etablissement: EtablissementDto | null = null;
  logoDataUrl: string | null = null;
  anneeLibelle = '';
  classes: ClasseDto[] = [];

  toutes: CarteAffichee[] = [];
  recherche = '';
  classeFiltre = '';
  niveaux: NiveauDto[] = [];
  niveauFiltre = '';

  chargement = false;
  erreur = '';
  actionEnCours: string | null = null;
  pdfEnCours: string | null = null;
  photoEnCours: string | null = null;

  // --- Modification des photos par classe, élève par élève ---
  modePhotosActif = false;
  elevesPhotosClasse: CarteAffichee[] = [];
  indexPhotos = 0;
  fichierPhotoCourant: File | null = null;
  previewPhotoCourante: string | null = null;
  enregistrementPhotoEnCours = false;

  constructor(
    private anneeService: AnneeScolaireService,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private eleveService: EleveService,
    private inscriptionService: InscriptionService,
    private carteService: CarteEleveService,
    private etablissementService: EtablissementService,
  ) {}

  ngOnInit(): void {
    this.charger();
  }

  /** Cartes filtrées (recherche + classe), toutes affichées ensemble, 3 par ligne. */
  get cartesFiltrees(): CarteAffichee[] {
    const q = this.recherche.trim().toLowerCase();
    return this.toutes.filter((c) => {
      if (this.niveauFiltre && c.niveau?.id !== this.niveauFiltre) return false;
      if (this.classeFiltre && c.classe?.id !== this.classeFiltre) return false;
      if (!q) return true;
      return `${c.eleve.prenom} ${c.eleve.nom} ${c.eleve.matricule}`.toLowerCase().includes(q);
    });
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';

    forkJoin({
      annee: this.anneeService.findActive(),
      niveaux: this.niveauService.findAll(),
      eleves: this.eleveService.findAll({ size: 2000 }),
      etab: this.etablissementService.getConfiguration().pipe(catchError(() => of(null))),
    })
      .pipe(
        switchMap(({ annee, niveaux, eleves, etab }) => {
          this.anneeLibelle = annee.libelle;
          this.etablissement = etab;
          this.niveaux = niveaux;
          return this.classeService.findByAnneeScolaire(annee.id, { size: 200 }).pipe(
            switchMap((pageClasses) => {
              this.classes = pageClasses.content;
              const parClasse = this.classes.length
                ? forkJoin(
                    this.classes.map((c) =>
                      this.inscriptionService
                        .findByClasse(c.id, { size: 1000, actifsUniquement: true })
                        .pipe(catchError(() => of(null))),
                    ),
                  )
                : of([]);
              return parClasse.pipe(
                switchMap((pages) => {
                  const elevesParId = new Map(eleves.content.map((e) => [e.id, e]));
                  const niveauxParId = new Map(niveaux.map((n) => [n.id, n]));
                  const lignes: CarteAffichee[] = [];
                  const dejaVus = new Set<string>();
                  pages.forEach((page, i) => {
                    const classe = this.classes[i];
                    (page?.content ?? [])
                      // élèves effectivement inscrits (dossier validé), une seule carte par élève
                      .filter((ins) => estAdmis(ins.statut))
                      .forEach((ins) => {
                        const eleve = elevesParId.get(ins.eleveId);
                        if (!eleve || dejaVus.has(eleve.id)) return;
                        dejaVus.add(eleve.id);
                        lignes.push({
                          eleve,
                          classe,
                          niveau: niveauxParId.get(classe.niveauId) ?? null,
                          carte: null,
                          qrDataUrl: null,
                          photoDataUrl: null,
                        });
                      });
                  });
                  lignes.sort((a, b) => `${a.eleve.nom} ${a.eleve.prenom}`.localeCompare(`${b.eleve.nom} ${b.eleve.prenom}`));
                  if (!lignes.length) return of(lignes);
                  return forkJoin(
                    lignes.map((l) =>
                      this.carteService.derniereActive(l.eleve.id, annee.id).pipe(catchError(() => of(null))),
                    ),
                  ).pipe(
                    switchMap((cartes) => {
                      cartes.forEach((c, i) => (lignes[i].carte = c));
                      return of(lignes);
                    }),
                  );
                }),
              );
            }),
          );
        }),
      )
      .subscribe({
        next: (lignes) => {
          this.revoquerPhotos();
          this.toutes = lignes;
          this.chargement = false;
          this.genererQrCodes();
          this.chargerPhotos();
          this.chargerLogo();
        },
        error: () => {
          this.erreur = 'Impossible de charger les cartes des élèves inscrits.';
          this.chargement = false;
        },
      });
  }

  private genererQrCodes(): void {
    this.toutes.forEach((l) => {
      if (!l.carte) return;
      QRCode.toDataURL(l.carte.qrCodeValeur, { margin: 0, width: 160, errorCorrectionLevel: 'M' })
        .then((url) => (l.qrDataUrl = url))
        .catch(() => (l.qrDataUrl = null));
    });
  }

  /** Les photos sont servies par un endpoint protégé par JWT : on les récupère en blob (pas de <img src> direct). */
  private chargerPhotos(): void {
    this.toutes
      .filter((l) => !!l.eleve.photo)
      .forEach((l) => {
        this.eleveService.obtenirPhoto(l.eleve.id).subscribe({
          next: (blob) => (l.photoDataUrl = URL.createObjectURL(blob)),
          error: () => (l.photoDataUrl = null),
        });
      });
  }

  private revoquerPhotos(): void {
    this.toutes.forEach((l) => {
      if (l.photoDataUrl) URL.revokeObjectURL(l.photoDataUrl);
    });
  }

  /** Même contrainte que les photos élèves : le logo est servi par un endpoint protégé par JWT. */
  private chargerLogo(): void {
    if (this.logoDataUrl) {
      URL.revokeObjectURL(this.logoDataUrl);
      this.logoDataUrl = null;
    }
    if (!this.etablissement?.logo) return;
    this.etablissementService.obtenirLogo(this.etablissement.id).subscribe({
      next: (blob) => (this.logoDataUrl = URL.createObjectURL(blob)),
      error: () => (this.logoDataUrl = null),
    });
  }

  ngOnDestroy(): void {
    this.revoquerPhotos();
    if (this.logoDataUrl) URL.revokeObjectURL(this.logoDataUrl);
    if (this.previewPhotoCourante) URL.revokeObjectURL(this.previewPhotoCourante);
  }

  photoSrc(l: CarteAffichee): string | null {
    return l.photoDataUrl;
  }

  initiales(l: CarteAffichee): string {
    return `${l.eleve.prenom?.[0] ?? ''}${l.eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  estActive(l: CarteAffichee): boolean {
    return l.carte?.statut === StatutCarte.ACTIVE;
  }

  get classesPourFiltre(): ClasseDto[] {
    return this.niveauFiltre ? this.classes.filter((c) => c.niveauId === this.niveauFiltre) : this.classes;
  }

  changerNiveauFiltre(): void {
    if (this.classeFiltre && !this.classesPourFiltre.some((c) => c.id === this.classeFiltre)) {
      this.classeFiltre = '';
    }
  }

  /** Historique des versions (numéro, date d'édition, statut) d'une carte - cf. CRT-07. */
  voirHistorique(l: CarteAffichee): void {
    this.carteService.historique(l.eleve.id).subscribe({
      next: (cartes) => {
        if (!cartes.length) {
          Swal.fire({ icon: 'info', title: 'Aucune carte générée', text: `Aucune carte n'a encore été générée pour ${l.eleve.prenom} ${l.eleve.nom}.` });
          return;
        }

        const ligneHtml = (c: CarteEleveDto) => `
          <tr>
            <td>v${c.numeroVersion}</td>
            <td>${this.formaterDate(c.dateEdition)}</td>
            <td>${this.formaterDate(c.dateValidite)}</td>
            <td>${this.badgeStatut(c.statut)}</td>
            <td>
              <button type="button" class="btn btn-sm btn-outline-primary btn-historique-pdf" data-id="${c.id}" ${c.fichierPdf ? '' : 'disabled'}>
                Télécharger
              </button>
            </td>
          </tr>`;

        Swal.fire({
          title: `Historique des cartes — ${l.eleve.prenom} ${l.eleve.nom}`,
          width: 600,
          html: `
            <div class="table-responsive text-start">
              <table class="table table-sm">
                <thead><tr><th>Version</th><th>Édition</th><th>Validité</th><th>Statut</th><th></th></tr></thead>
                <tbody>${cartes.map(ligneHtml).join('')}</tbody>
              </table>
            </div>`,
          confirmButtonText: 'Fermer',
          didOpen: (popup) => {
            popup.querySelectorAll<HTMLButtonElement>('.btn-historique-pdf').forEach((bouton) => {
              bouton.addEventListener('click', () => {
                const id = bouton.getAttribute('data-id');
                const carte = cartes.find((c) => c.id === id);
                if (carte) this.carteService.telecharger(carte.id, this.nomFichierCarte(l, `-v${carte.numeroVersion}`));
              });
            });
          },
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "Impossible de charger l'historique des cartes." }),
    });
  }

  /** Nom de fichier téléchargé : matricule + nom de l'élève (plus lisible qu'un matricule seul). */
  private nomFichierCarte(l: CarteAffichee, suffixe = ''): string {
    const nomComplet = `${l.eleve.prenom}-${l.eleve.nom}`
      .normalize('NFD').replace(/[̀-ͯ]/g, '')
      .replace(/[^a-zA-Z0-9]+/g, '-').replace(/^-+|-+$/g, '');
    return `carte-${l.eleve.matricule}-${nomComplet}${suffixe}.pdf`;
  }

  private formaterDate(date: string | null): string {
    if (!date) return '-';
    const d = new Date(date);
    return d.toLocaleDateString('fr-FR');
  }

  private badgeStatut(statut: StatutCarte): string {
    if (statut === StatutCarte.ACTIVE) return '<span class="badge bg-light-success text-success">Active</span>';
    if (statut === StatutCarte.ANNULEE) return '<span class="badge bg-light-danger text-danger">Annulée</span>';
    return '<span class="badge bg-light-secondary text-secondary">Expirée</span>';
  }

  /** Réémet une carte perdue/abîmée (nouvelle version, cf. CRT-06) et propose le téléchargement immédiat. */
  dupliquer(l: CarteAffichee): void {
    if (!l.carte) return;
    const carteId = l.carte.id;

    Swal.fire({
      icon: 'warning',
      title: 'Réémettre cette carte (perdue ou abîmée) ?',
      text: `Une nouvelle version sera générée pour ${l.eleve.prenom} ${l.eleve.nom} ; l'ancienne carte sera annulée.`,
      showCancelButton: true,
      confirmButtonText: 'Réémettre',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.actionEnCours = carteId;
      this.carteService.dupliquer(carteId).subscribe({
        next: (nouvelleCarte) => {
          this.actionEnCours = null;
          l.carte = nouvelleCarte;
          Swal.fire({
            icon: 'success',
            title: `Nouvelle carte générée (v${nouvelleCarte.numeroVersion})`,
            text: 'Télécharger la carte maintenant ?',
            showCancelButton: true,
            confirmButtonText: 'Télécharger',
            cancelButtonText: 'Plus tard',
          }).then((resultTelechargement) => {
            if (!resultTelechargement.isConfirmed) return;
            this.carteService.telecharger(nouvelleCarte.id, this.nomFichierCarte(l, `-v${nouvelleCarte.numeroVersion}`));
          });
        },
        error: (err) => {
          this.actionEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "La réémission a échoué." });
        },
      });
    });
  }

  /**
   * Aperçu PDF : on capture la carte telle qu'affichée à l'écran (même modèle que la vue)
   * et on la place dans un PDF au format carte bancaire (85,6 mm de large).
   */
  async voirPdf(l: CarteAffichee): Promise<void> {
    if (!l.carte) return;
    const element = document.getElementById(`carte-${l.eleve.id}`);
    if (!element) return;
    const nomFichier = this.nomFichierCarte(l, `-v${l.carte.numeroVersion}`);

    this.pdfEnCours = l.eleve.id;
    try {
      const [{ default: html2canvas }, { jsPDF }] = await Promise.all([import('html2canvas'), import('jspdf')]);
      const canvas = await html2canvas(element, {
        scale: 4, // haute définition pour l'impression
        backgroundColor: null,
        useCORS: true,
        logging: false,
        onclone: (doc) => {
          // Pas d'ombre portée dans le PDF.
          const clone = doc.getElementById(`carte-${l.eleve.id}`);
          if (clone) clone.style.boxShadow = 'none';
        },
      });

      const largeurMm = 85.6;
      const hauteurMm = (largeurMm * canvas.height) / canvas.width;
      const pdf = new jsPDF({ orientation: 'landscape', unit: 'mm', format: [largeurMm, hauteurMm] });
      pdf.addImage(canvas.toDataURL('image/png'), 'PNG', 0, 0, largeurMm, hauteurMm);
      const url = window.URL.createObjectURL(pdf.output('blob'));

      Swal.fire({
        title: `Carte de ${l.eleve.prenom} ${l.eleve.nom}`,
        html: `<iframe src="${url}" style="width:100%;height:65vh;border:0"></iframe>`,
        width: 640,
        showCancelButton: true,
        confirmButtonText: 'Télécharger',
        cancelButtonText: 'Fermer',
        didClose: () => window.URL.revokeObjectURL(url),
      }).then((result) => {
        if (!result.isConfirmed) return;
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nomFichier;
        lien.click();
      });
    } catch {
      Swal.fire({ icon: 'error', title: 'Aperçu indisponible', text: 'Impossible de générer le PDF de la carte.' });
    } finally {
      this.pdfEnCours = null;
    }
  }

  annuler(l: CarteAffichee): void {
    if (!l.carte) return;
    const carteId = l.carte.id;

    Swal.fire({
      icon: 'warning',
      title: 'Annuler cette carte ?',
      text: `La carte de ${l.eleve.prenom} ${l.eleve.nom} ne sera plus valide.`,
      showCancelButton: true,
      confirmButtonText: 'Oui, annuler',
      cancelButtonText: 'Non',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.actionEnCours = carteId;
      this.carteService.annuler(carteId).subscribe({
        next: () => {
          this.actionEnCours = null;
          l.carte = null;
          Swal.fire({ icon: 'success', title: 'Carte annulée', timer: 1500, showConfirmButton: false });
        },
        error: (err) => {
          this.actionEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'annulation a échoué." });
        },
      });
    });
  }

  imprimer(): void {
    window.print();
  }

  // ---------- Modification de la photo, élève par élève (cf. demande "modifier des cartes en groupe ou un à un") ----------

  /** Modification ponctuelle, pour un seul élève (bouton sur chaque carte de la grille). */
  modifierPhoto(l: CarteAffichee): void {
    Swal.fire({
      title: `Photo de ${l.eleve.prenom} ${l.eleve.nom}`,
      input: 'file',
      inputAttributes: { accept: 'image/jpeg,image/png' },
      showCancelButton: true,
      confirmButtonText: 'Enregistrer',
      cancelButtonText: 'Annuler',
      inputValidator: (fichier) => (!fichier ? 'Veuillez choisir une photo.' : undefined),
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      this.enregistrerPhotoPour(l, result.value as File).subscribe({
        next: () => Swal.fire({ icon: 'success', title: 'Photo mise à jour', timer: 1500, showConfirmButton: false }),
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'envoi de la photo a échoué." }),
      });
    });
  }

  /** Envoie la photo et met à jour l'affichage de cette carte précise, sans recharger toute la grille. */
  private enregistrerPhotoPour(l: CarteAffichee, fichier: File) {
    this.photoEnCours = l.eleve.id;
    return this.eleveService.uploaderPhoto(l.eleve.id, fichier).pipe(
      // Le serveur a recadré la photo : c'est la sienne qui s'affiche.
      switchMap((eleve) => this.eleveService.obtenirPhoto(l.eleve.id).pipe(map((photo) => ({ eleve, photo })))),
      tap(({ eleve, photo }) => {
        if (l.photoDataUrl) URL.revokeObjectURL(l.photoDataUrl);
        l.eleve = eleve;
        l.photoDataUrl = URL.createObjectURL(photo);
      }),
      finalize(() => (this.photoEnCours = null)),
    );
  }

  /** Mode "groupe" : parcourt une classe entière élève par élève pour saisir les photos manquantes rapidement. */
  demarrerModePhotos(): void {
    if (!this.classeFiltre) return;
    this.elevesPhotosClasse = this.toutes.filter((l) => l.classe?.id === this.classeFiltre);
    if (!this.elevesPhotosClasse.length) return;
    this.indexPhotos = 0;
    this.annulerSelectionPhoto();
    this.modePhotosActif = true;
  }

  get eleveCourantPhotos(): CarteAffichee | null {
    return this.elevesPhotosClasse[this.indexPhotos] ?? null;
  }

  onFichierPhotoChange(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0] ?? null;
    this.annulerSelectionPhoto();
    if (!fichier) return;
    this.fichierPhotoCourant = fichier;
    this.previewPhotoCourante = URL.createObjectURL(fichier);
  }

  private annulerSelectionPhoto(): void {
    if (this.previewPhotoCourante) URL.revokeObjectURL(this.previewPhotoCourante);
    this.previewPhotoCourante = null;
    this.fichierPhotoCourant = null;
  }

  /** Enregistre la photo sélectionnée pour l'élève courant puis passe automatiquement au suivant. */
  enregistrerPhotoEtSuivant(): void {
    const eleveCourant = this.eleveCourantPhotos;
    if (!eleveCourant || !this.fichierPhotoCourant) return;
    this.enregistrementPhotoEnCours = true;
    this.enregistrerPhotoPour(eleveCourant, this.fichierPhotoCourant).subscribe({
      complete: () => (this.enregistrementPhotoEnCours = false),
      next: () => {
        // L'aperçu et la photo affichée sur la carte sont deux URL de blob distinctes (créées
        // séparément à partir du même fichier) : l'aperçu doit être révoqué explicitement ici.
        if (this.previewPhotoCourante) URL.revokeObjectURL(this.previewPhotoCourante);
        this.previewPhotoCourante = null;
        this.fichierPhotoCourant = null;
        this.photoSuivante();
      },
      error: (err) => {
        this.enregistrementPhotoEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'envoi de la photo a échoué." });
      },
    });
  }

  photoPrecedente(): void {
    if (this.indexPhotos <= 0) return;
    this.annulerSelectionPhoto();
    this.indexPhotos--;
  }

  photoSuivante(): void {
    this.annulerSelectionPhoto();
    if (this.indexPhotos >= this.elevesPhotosClasse.length - 1) {
      this.terminerModePhotos();
      return;
    }
    this.indexPhotos++;
  }

  terminerModePhotos(): void {
    this.annulerSelectionPhoto();
    this.modePhotosActif = false;
    this.elevesPhotosClasse = [];
  }

  verOnglet(onglet: 'cartes' | 'parametrage'): void {
    this.ongletActif = onglet;
    if (onglet === 'cartes') {
      // Le paramétrage peut avoir changé les couleurs/textes de la carte : on recharge.
      this.charger();
    }
  }

  trackById(_: number, l: CarteAffichee): string {
    return l.eleve.id;
  }
}

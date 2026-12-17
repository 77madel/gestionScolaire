import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { Observable, catchError, concatMap, forkJoin, from, map, of, tap } from 'rxjs';
import { EleveService, StatutDossier, StatutScolarite, TuteurService } from '@core';
import * as XLSX from 'xlsx';
import Swal from 'sweetalert2';

interface LigneImport {
  ligne: number;
  nom: string;
  prenom: string;
  dateNaissance: string;
  lieuNaissance: string;
  sexe: 'M' | 'F' | '';
  adresse: string;
  tuteurNom: string;
  tuteurPrenom: string;
  tuteurLien: string;
  tuteurTelephone: string;
  tuteurEmail: string;
  erreurs: string[];
  statut: 'A_IMPORTER' | 'EN_COURS' | 'IMPORTE' | 'ECHEC';
  message?: string;
  doublonPotentiel?: boolean;
}

/**
 * Import en masse d'élèves (et de leur tuteur principal, en option) depuis un fichier Excel.
 * Colonnes attendues, dans l'ordre (cf. telechargerModele) : Nom, Prénom, Date de naissance
 * (JJ/MM/AAAA), Lieu de naissance, Sexe (M/F), Adresse, puis les 5 colonnes "Tuteur - ...".
 * La lecture se fait par position de colonne (pas par nom d'en-tête) pour rester robuste.
 */
@Component({
  selector: 'app-eleve-import',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './eleve-import.component.html',
})
export class EleveImportComponent {
  lignes: LigneImport[] = [];
  nomFichier = '';
  analyseEnCours = false;
  importEnCours = false;
  importTermine = false;
  progression = 0;

  constructor(
    private eleveService: EleveService,
    private tuteurService: TuteurService,
    private router: Router
  ) {}

  /** Exclut les lignes déjà importées avec succès : un nouveau clic sur "Importer" ne les recrée pas en double. */
  get lignesValides(): LigneImport[] {
    return this.lignes.filter((l) => !l.erreurs.length && l.statut !== 'IMPORTE');
  }

  get lignesInvalides(): LigneImport[] {
    return this.lignes.filter((l) => l.erreurs.length);
  }

  get reussites(): number {
    return this.lignes.filter((l) => l.statut === 'IMPORTE').length;
  }

  get echecs(): number {
    return this.lignes.filter((l) => l.statut === 'ECHEC').length;
  }

  onFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0];
    if (!fichier) return;

    this.nomFichier = fichier.name;
    this.analyseEnCours = true;
    this.importTermine = false;
    this.lignes = [];

    const lecteur = new FileReader();
    lecteur.onload = (e) => {
      try {
        const donnees = new Uint8Array(e.target?.result as ArrayBuffer);
        const classeur = XLSX.read(donnees, { type: 'array', cellDates: true });
        const feuille = classeur.Sheets[classeur.SheetNames[0]];
        const lignesBrutes: unknown[][] = XLSX.utils.sheet_to_json(feuille, {
          header: 1,
          raw: false,
          defval: '',
        });

        this.lignes = lignesBrutes
          .slice(1) // on ignore la ligne d'en-têtes
          .filter((ligne) => ligne.some((cellule) => String(cellule ?? '').trim() !== ''))
          .map((ligne, index) => this.analyserLigne(ligne, index + 2));
        this.verifierDoublons();
      } catch {
        Swal.fire({
          icon: 'error',
          title: 'Fichier illisible',
          text: 'Vérifiez que le fichier est bien un export Excel/CSV valide.',
        });
      } finally {
        this.analyseEnCours = false;
      }
    };
    lecteur.readAsArrayBuffer(fichier);
  }

  private analyserLigne(ligne: unknown[], numeroLigne: number): LigneImport {
    const texte = (v: unknown) => String(v ?? '').trim();

    const nom = texte(ligne[0]);
    const prenom = texte(ligne[1]);
    const dateNaissance = this.parserDate(ligne[2]);
    const lieuNaissance = texte(ligne[3]);
    const sexeBrut = texte(ligne[4]).toUpperCase();
    const sexe: 'M' | 'F' | '' = sexeBrut.startsWith('M') ? 'M' : sexeBrut.startsWith('F') ? 'F' : '';
    const adresse = texte(ligne[5]);
    const tuteurNom = texte(ligne[6]);
    const tuteurPrenom = texte(ligne[7]);
    const tuteurLien = texte(ligne[8]);
    const tuteurTelephone = texte(ligne[9]);
    const tuteurEmail = texte(ligne[10]);

    const erreurs: string[] = [];
    if (!nom) erreurs.push('Nom manquant');
    if (!prenom) erreurs.push('Prénom manquant');
    if (!dateNaissance) erreurs.push('Date de naissance invalide');
    if (!sexe) erreurs.push('Sexe invalide');
    if (tuteurNom && (!tuteurPrenom || !tuteurLien || !tuteurTelephone)) {
      erreurs.push('Informations du tuteur incomplètes');
    }

    return {
      ligne: numeroLigne,
      nom,
      prenom,
      dateNaissance: dateNaissance ?? '',
      lieuNaissance,
      sexe,
      adresse,
      tuteurNom,
      tuteurPrenom,
      tuteurLien,
      tuteurTelephone,
      tuteurEmail,
      erreurs,
      statut: 'A_IMPORTER',
    };
  }

  /** Accepte un objet Date (cellule Excel formatée date) ou une chaîne JJ/MM/AAAA ou AAAA-MM-JJ. */
  private parserDate(valeur: unknown): string | null {
    if (valeur instanceof Date && !isNaN(valeur.getTime())) {
      return valeur.toISOString().substring(0, 10);
    }
    const texte = String(valeur ?? '').trim();
    if (!texte) return null;

    const matchFr = texte.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})$/);
    if (matchFr) {
      const [, j, m, a] = matchFr;
      return `${a}-${m.padStart(2, '0')}-${j.padStart(2, '0')}`;
    }
    const matchIso = texte.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
    if (matchIso) {
      const [, a, m, j] = matchIso;
      return `${a}-${m.padStart(2, '0')}-${j.padStart(2, '0')}`;
    }
    return null;
  }

  telechargerModele(): void {
    const entetes = [
      'Nom', 'Prénom', 'Date de naissance (JJ/MM/AAAA)', 'Lieu de naissance', 'Sexe (M/F)', 'Adresse',
      'Tuteur - Nom', 'Tuteur - Prénom', 'Tuteur - Lien de parenté', 'Tuteur - Téléphone', 'Tuteur - Email',
    ];
    const exemple = [
      'Diarra', 'Fatoumata', '12/05/2013', 'Bamako', 'F', 'Rue 12, Bamako',
      'Diarra', 'Oumar', 'Père', '0100000000', 'oumar.diarra@mail.com',
    ];
    const feuille = XLSX.utils.aoa_to_sheet([entetes, exemple]);
    const classeur = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(classeur, feuille, 'Élèves');
    XLSX.writeFile(classeur, 'modele-import-eleves.xlsx');
  }

  /** Vérifie les doublons (nom, prénom, date de naissance) avant validation - cf. INS-05. */
  private verifierDoublons(): void {
    const candidates = this.lignes.filter((l) => !l.erreurs.length);
    if (!candidates.length) return;

    forkJoin(
      candidates.map((l) =>
        this.eleveService.detecterDoublons(l.nom, l.prenom, l.dateNaissance).pipe(
          tap((doublons) => (l.doublonPotentiel = doublons.length > 0)),
          catchError(() => of(null))
        )
      )
    ).subscribe();
  }

  lancerImport(): void {
    const aImporter = this.lignesValides;
    if (!aImporter.length) return;

    const doublons = aImporter.filter((l) => l.doublonPotentiel);
    if (doublons.length) {
      Swal.fire({
        icon: 'warning',
        title: 'Doublons potentiels détectés',
        html:
          `${doublons.length} ligne(s) correspondent peut-être à des élèves déjà existants :<br>` +
          doublons
            .map((l) => `Ligne ${l.ligne} : ${l.prenom} ${l.nom}`)
            .join('<br>'),
        showCancelButton: true,
        confirmButtonText: 'Importer quand même',
        cancelButtonText: 'Annuler',
      }).then((result) => {
        if (result.isConfirmed) this.demarrerImport(aImporter);
      });
      return;
    }

    this.demarrerImport(aImporter);
  }

  private demarrerImport(aImporter: LigneImport[]): void {
    this.importEnCours = true;
    this.importTermine = false;
    this.progression = 0;

    from(aImporter)
      .pipe(concatMap((ligne) => this.importerLigne(ligne)))
      .subscribe({
        complete: () => {
          this.importEnCours = false;
          this.importTermine = true;
          const toutReussi = this.echecs === 0;
          Swal.fire({
            icon: toutReussi ? 'success' : 'warning',
            title: 'Import terminé',
            text: `${this.reussites} / ${aImporter.length} élève(s) importé(s).`,
          }).then(() => {
            // Tout a réussi : plus rien à corriger sur cette page - on repart vers la liste pour éviter
            // qu'un nouveau clic sur "Importer" ne recrée les mêmes élèves (cf. signalement utilisateur).
            // En cas d'échec partiel, on reste pour que l'utilisateur voie le détail ligne par ligne.
            if (toutReussi) this.router.navigate(['/ecole/eleves']);
          });
        },
      });
  }

  private importerLigne(ligne: LigneImport): Observable<unknown> {
    ligne.statut = 'EN_COURS';

    const payload = {
      nom: ligne.nom,
      prenom: ligne.prenom,
      dateNaissance: ligne.dateNaissance,
      lieuNaissance: ligne.lieuNaissance || null,
      sexe: ligne.sexe as 'M' | 'F',
      adresse: ligne.adresse || null,
      statutScolarite: StatutScolarite.EN_ATTENTE_DECISION,
      statutDossier: StatutDossier.EN_ATTENTE,
      utilisateurId: null,
    };

    return this.eleveService.create(payload).pipe(
      concatMap((eleve) => {
        if (!ligne.tuteurNom) return of(eleve);
        const tuteurPayload = {
          eleveId: eleve.id,
          nom: ligne.tuteurNom,
          prenom: ligne.tuteurPrenom,
          lienParente: ligne.tuteurLien,
          telephone: ligne.tuteurTelephone,
          email: ligne.tuteurEmail || null,
          tuteurPrincipal: true,
        };
        return this.tuteurService.create(tuteurPayload).pipe(
          catchError(() => of(null)),
          map(() => eleve),
        );
      }),
      tap(() => (ligne.statut = 'IMPORTE')),
      catchError((err) => {
        ligne.statut = 'ECHEC';
        ligne.message = err?.message || 'Erreur lors de la création.';
        return of(null);
      }),
      tap(() => this.progression++),
    );
  }
}

import { Component, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, catchError, concatMap, finalize, from, map, of, switchMap } from 'rxjs';
import * as XLSX from 'xlsx';
import Swal from 'sweetalert2';
import {
  AnneeScolaireService, ClasseDto, ClasseService, EleveDto, EleveService, InscriptionService, RessemblanceDto, StatutDossier, StatutScolarite, TuteurService, TypeInscription, confirmer, naissance,
} from '@core';

const LIGNES_MAX = 1000;

/** Colonnes du modèle, lues par leur place ; les nouvelles s'ajoutent à la fin pour que les anciens fichiers restent bons. */
const COLONNES = [
  'Nom', 'Prénom', 'Date de naissance (JJ/MM/AAAA, ou seulement AAAA)', 'Lieu de naissance', 'Sexe (M/F)', 'Adresse',
  'Tuteur - Nom', 'Tuteur - Prénom', 'Tuteur - Lien de parenté', 'Tuteur - Téléphone', 'Tuteur - Email',
  'Classe', 'Père', 'Mère', 'Nationalité', 'Commune', 'NINA', 'Matricule officiel', 'Tuteur - WhatsApp', "École d'origine",
];
const EXEMPLE = [
  'Diarra', 'Fatoumata', '12/05/2013', 'Bamako', 'F', 'Rue 12, Bamako', 'Diarra', 'Oumar', 'Père', '70000000', 'oumar.diarra@exemple.ml',
  '7e A', 'Oumar Diarra', 'Awa Keita', 'Malienne', 'Commune III', '', '', '', '',
];

interface LigneImport {
  ligne: number;
  textes: string[];
  eleve: Partial<EleveDto>;
  classe: ClasseDto | null;
  erreurs: string[];
  doublons: RessemblanceDto[];
  ignorer: boolean;
  statut: 'A_IMPORTER' | 'EN_COURS' | 'IMPORTE' | 'ECHEC';
  message: string;
}

/** Import d'élèves depuis Excel : tout est contrôlé et montré avant d'enregistrer quoi que ce soit (INS-10). */
@Component({
  selector: 'app-eleve-import',
  imports: [RouterLink, FeatherModule],
  templateUrl: './eleve-import.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class EleveImportComponent implements OnInit {
  lignes: LigneImport[] = [];
  classes: ClasseDto[] = [];
  nomFichier = '';
  analyse = false;
  enCours = false;
  termine = false;
  progression = 0;
  aFaire = 0;
  readonly naissance = naissance;

  constructor(
    private eleves: EleveService,
    private tuteurs: TuteurService,
    private inscriptions: InscriptionService,
    private annees: AnneeScolaireService,
    private classesService: ClasseService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 100 }))).subscribe({ next: (p) => (this.classes = p.content), error: () => undefined });
  }

  /** Une ligne déjà importée ne repart jamais une seconde fois. */
  get valides(): LigneImport[] {
    return this.lignes.filter((l) => !l.erreurs.length && !l.ignorer && l.statut !== 'IMPORTE');
  }

  get aCorriger(): LigneImport[] {
    return this.lignes.filter((l) => l.erreurs.length || l.message);
  }

  get reussies(): number {
    return this.lignes.filter((l) => l.statut === 'IMPORTE').length;
  }

  get ressemblances(): number {
    return this.lignes.filter((l) => l.doublons.length).length;
  }

  choisir(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    this.nomFichier = fichier.name;
    this.analyse = true;
    this.termine = false;
    this.lignes = [];
    fichier
      .arrayBuffer()
      .then((contenu) => {
        const classeur = XLSX.read(contenu, { type: 'array', cellDates: true });
        const brutes: unknown[][] = XLSX.utils.sheet_to_json(classeur.Sheets[classeur.SheetNames[0]], { header: 1, raw: true, defval: '', blankrows: true });
        const lignes = brutes.map((cellules, i) => ({ cellules, numero: i + 1 })).slice(1).filter((l) => l.cellules.some((c) => String(c ?? '').trim()));
        if (lignes.length > LIGNES_MAX) throw new Error(`Ce fichier a ${lignes.length} lignes : importez ${LIGNES_MAX} élèves au plus à la fois.`);
        this.lignes = lignes.map((l) => this.lire(l.cellules, l.numero));
        this.reperer();
      })
      .catch((e: Error) => Swal.fire({ icon: 'error', title: 'Fichier non lu', text: e.message.startsWith('Ce fichier') ? e.message : "Vérifiez que c'est bien un fichier Excel." }))
      .finally(() => (this.analyse = false));
  }

  private lire(cellules: unknown[], ligne: number): LigneImport {
    const textes = COLONNES.map((_, i) => (cellules[i] instanceof Date ? this.jour(cellules[i] as Date) : String(cellules[i] ?? '').trim()));
    const [nom, prenom, quand, lieu, sexe, adresse, tNom, tPrenom, tLien, tTel, tMail, classe, pere, mere, nationalite, commune, nina, officiel, , ecole] = textes;
    const date = this.date(quand);
    const erreurs: string[] = [];
    if (!nom) erreurs.push('Nom manquant');
    if (!prenom) erreurs.push('Prénom manquant');
    if (!date) erreurs.push('Date de naissance illisible');
    else if (date > new Date().toISOString().slice(0, 10)) erreurs.push('Date de naissance dans le futur');
    const s = sexe.toUpperCase().charAt(0);
    if (s !== 'M' && s !== 'F') erreurs.push('Sexe : écrivez M ou F');
    if ((tNom || tPrenom || tTel) && !(tNom && tPrenom && tLien && tTel)) erreurs.push('Tuteur incomplet : nom, prénom, lien et téléphone');
    if (tMail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(tMail)) erreurs.push('E-mail du tuteur invalide');
    const trouvee = classe ? this.classes.find((c) => c.nom.replace(/\s/g, '').toLowerCase() === classe.replace(/\s/g, '').toLowerCase()) ?? null : null;
    if (classe && !trouvee) erreurs.push(`Classe inconnue : ${classe}`);
    const limites: [string, string, number][] = [
      ['Nom', nom, 100], ['Prénom', prenom, 100], ['Lieu de naissance', lieu, 100], ['Adresse', adresse, 255], ['Père', pere, 200], ['Mère', mere, 200], ['Nationalité', nationalite, 60],
      ['Commune', commune, 100], ['NINA', nina, 20], ['Matricule officiel', officiel, 30], ['Téléphone', tTel, 20], ["École d'origine", ecole, 150],
    ];
    limites.filter(([, v, max]) => v.length > max).forEach(([n, , max]) => erreurs.push(`${n} : ${max} caractères au plus`));
    return {
      ligne, textes, classe: trouvee, erreurs, doublons: [], ignorer: false, statut: 'A_IMPORTER', message: '',
      eleve: {
        nom, prenom, dateNaissance: date, naissanceApproximative: /^\d{4}$/.test(quand), lieuNaissance: lieu || null, sexe: s as 'M' | 'F', adresse: adresse || null, nomPere: pere || null,
        nomMere: mere || null, nationalite: nationalite || null, commune: commune || null, nina: nina || null, matriculeOfficiel: officiel || null,
      },
    };
  }

  /** Une date Excel tombe parfois quelques secondes avant minuit : midi évite de reculer d'un jour. */
  private jour(d: Date): string {
    const m = new Date(d.getTime() + 12 * 3_600_000);
    return `${String(m.getDate()).padStart(2, '0')}/${String(m.getMonth() + 1).padStart(2, '0')}/${m.getFullYear()}`;
  }

  /** « 12/05/2013 », « 2013-05-12 » ou seulement « 2013 » ; vide si la date n'existe pas. */
  private date(texte: string): string {
    if (/^(19|20)\d{2}$/.test(texte)) return `${texte}-01-01`;
    const fr = texte.match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$/);
    const iso = texte.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
    const [a, m, j] = fr ? [fr[3], fr[2], fr[1]] : iso ? iso.slice(1) : [];
    if (!a) return '';
    const valeur = `${a}-${m.padStart(2, '0')}-${j.padStart(2, '0')}`;
    const lue = new Date(`${valeur}T00:00:00Z`);
    return !isNaN(lue.getTime()) && lue.toISOString().startsWith(valeur) ? valeur : '';
  }

  /** Deux lignes identiques du fichier, puis les élèves déjà enregistrés dans l'école. */
  private reperer(): void {
    const vues = new Map<string, number>();
    this.lignes.forEach((l) => {
      const cle = [l.eleve.nom, l.eleve.prenom, l.eleve.dateNaissance].join('|').toLowerCase();
      const autre = vues.get(cle);
      if (autre) l.erreurs.push(`Même élève que la ligne ${autre}`);
      else vues.set(cle, l.ligne);
    });
    const bonnes = this.lignes.filter((l) => !l.erreurs.length);
    if (!bonnes.length) return;
    this.analyse = true;
    this.eleves
      .chercherDoublonsLot(
        bonnes.map((l) => ({
          nom: l.eleve.nom as string, prenom: l.eleve.prenom as string, dateNaissance: l.eleve.dateNaissance as string, naissanceApproximative: !!l.eleve.naissanceApproximative,
          nomPere: l.eleve.nomPere, nomMere: l.eleve.nomMere, telephones: l.textes[9] ? [l.textes[9]] : [],
        }))
      )
      .pipe(finalize(() => (this.analyse = false)))
      .subscribe({
        // Un élève qui existe peut-être déjà ne part pas sans qu'on l'ait choisi.
        next: (r) => r.forEach((d, i) => Object.assign(bonnes[i], { doublons: d, ignorer: d.length > 0 })),
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Doublons non vérifiés', text: e.message }),
      });
  }

  importer(): void {
    const lignes = this.valides;
    const sansClasse = lignes.filter((l) => !l.classe).length;
    confirmer(`Importer ${lignes.length} élève(s) ?`, 'Importer', sansClasse ? `${sansClasse} sans classe : ils seront enregistrés mais pas inscrits.` : 'Leurs inscriptions iront dans la file à valider.').subscribe(() => {
      this.enCours = true;
      this.termine = false;
      this.progression = 0;
      this.aFaire = lignes.length;
      from(lignes)
        .pipe(concatMap((l) => this.importerLigne(l)))
        .subscribe({
          complete: () => {
            this.enCours = false;
            this.termine = true;
            if (!this.aCorriger.length) {
              Swal.fire({ icon: 'success', title: `${this.reussies} élève(s) importé(s)`, timer: 1800, showConfirmButton: false });
              this.router.navigate(['/ecole/eleves']);
            }
          },
        });
    });
  }

  private importerLigne(l: LigneImport): Observable<unknown> {
    l.statut = 'EN_COURS';
    l.message = '';
    const suite = (nom: string, action: Observable<unknown>) =>
      action.pipe(
        catchError((e: Error) => {
          l.message += `${nom} : ${e.message} `;
          return of(null);
        })
      );
    return this.eleves
      .create({ ...l.eleve, statutScolarite: StatutScolarite.EN_ATTENTE_DECISION, statutDossier: StatutDossier.EN_ATTENTE, utilisateurId: null })
      .pipe(
        concatMap((e) => {
          l.statut = 'IMPORTE';
          const [, , , , , adresse, nom, prenom, lienParente, telephone, email, , , , , , , , whatsapp] = l.textes;
          const tuteur = nom
            ? suite('Tuteur non enregistré', this.tuteurs.create({ eleveId: e.id, nom, prenom, lienParente, telephone, email: email || null, adresse: adresse || null, numeroWhatsapp: whatsapp || null, tuteurPrincipal: true }))
            : of(null);
          return tuteur.pipe(map(() => e));
        }),
        concatMap((e) =>
          l.classe
            ? suite(
                'Non inscrit',
                this.inscriptions.inscrire(e.id, l.classe.id, TypeInscription.NOUVELLE, {
                  origine: l.textes[19] ? 'TRANSFERT' : 'FAMILLE', etablissementOrigine: l.textes[19] || null, canalSaisie: 'IMPORT',
                })
              )
            : of(null)
        ),
        catchError((e: Error) => {
          l.statut = 'ECHEC';
          l.message = e.message;
          return of(null);
        }),
        finalize(() => this.progression++)
      );
  }

  telechargerModele(): void {
    this.ecrire([COLONNES, EXEMPLE], 'Élèves', 'modele-import-eleves.xlsx');
  }

  /** Les lignes à reprendre, dans le format du modèle : on corrige et on importe ce fichier. */
  telechargerErreurs(): void {
    this.ecrire([[...COLONNES, 'À corriger'], ...this.aCorriger.map((l) => [...l.textes, `Ligne ${l.ligne} : ${[...l.erreurs, l.message].filter(Boolean).join(' ; ')}`])], 'À corriger', 'eleves-a-corriger.xlsx');
  }

  private ecrire(lignes: string[][], feuille: string, nom: string): void {
    const classeur = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(classeur, XLSX.utils.aoa_to_sheet(lignes), feuille);
    XLSX.writeFile(classeur, nom);
  }
}

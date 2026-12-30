import { Component, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AffectationEnseignantDto,
  AffectationEnseignantService,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EnseignantDto,
  EnseignantService,
  ExportService,
  MatiereDto,
  MatiereService,
  SiDroitEcoleDirective,
  VieClassesService,
  executer,
} from '@core';
import { filter, from, map, switchMap } from 'rxjs';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-affectation-enseignant-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, FormsModule, RouterLink, FeatherModule],
  templateUrl: './affectation-enseignant-list.component.html',
  styleUrls: ['./affectation-enseignant-list.component.scss'],
})
export class AffectationEnseignantListComponent implements OnInit {
  ongletActif: 'par-enseignant' | 'par-classe' = 'par-enseignant';

  anneeScolaireActiveId = '';
  anneeLibelle = '';
  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  erreur = '';

  // --- Par enseignant (ajout/retrait d'affectations) ---
  rechercheEnseignant = '';
  resultatsEnseignants: EnseignantDto[] = [];
  enseignantSelectionne: EnseignantDto | null = null;
  affectationsEnseignant: AffectationEnseignantDto[] = [];
  chargementAffectations = false;

  /** Affectations cochées, pour réunir des classes. */
  choisies = new Set<string>();

  nouvelleClasseId = '';
  nouvelleMatiereId = '';
  nouveauVolumeHoraire = 1;
  enregistrementEnCours = false;

  // --- Par classe (consultation) ---
  classeFiltre = '';
  affectationsClasse: AffectationEnseignantDto[] = [];
  chargementAffectationsClasse = false;
  enseignantsParId: Record<string, EnseignantDto> = {};

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private enseignantService: EnseignantService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private affectationEnseignantService: AffectationEnseignantService,
    private exportService: ExportService,
    private vieClasses: VieClassesService
  ) {}

  ngOnInit(): void {
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireActiveId = annee.id;
        this.anneeLibelle = annee.libelle;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => (this.classes = p.content) });
      },
      error: () => (this.erreur = "Aucune année scolaire active n'est configurée côté serveur."),
    });
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
  }

  verOnglet(onglet: 'par-enseignant' | 'par-classe'): void {
    this.ongletActif = onglet;
  }

  nomClasse(classeId: string): string {
    return this.classes.find((c) => c.id === classeId)?.nom ?? '...';
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '...';
  }

  get totalVolumeHoraire(): number {
    // Des classes réunies suivent un seul cours : il ne compte qu'une fois.
    const vus = new Set<string>();
    return this.affectationsEnseignant.reduce((somme, a) => {
      const cours = a.codeRegroupement ? `${a.codeRegroupement}/${a.matiereId}` : a.id;
      if (vus.has(cours)) return somme;
      vus.add(cours);
      return somme + a.volumeHoraire;
    }, 0);
  }

  get depasseLaCharge(): boolean {
    const max = this.enseignantSelectionne?.volumeHoraireMax;
    return max != null && this.totalVolumeHoraire > max;
  }

  /** Édite la fiche de charge horaire de l'enseignant (PDF) - cf. CLS-08. */
  imprimerFicheCharge(): void {
    if (!this.enseignantSelectionne) return;
    const nomFichier = `fiche-charge-${this.enseignantSelectionne.matriculeEnseignant}.pdf`;
    this.exportService.exporterFicheChargeEnseignant(this.enseignantSelectionne.id, nomFichier);
  }

  // ---------- Par enseignant ----------

  rechercherEnseignant(): void {
    if (!this.rechercheEnseignant.trim()) {
      this.resultatsEnseignants = [];
      return;
    }
    this.enseignantService.findAll({ q: this.rechercheEnseignant, size: 10 }).subscribe({
      next: (page) => (this.resultatsEnseignants = page.content),
    });
  }

  selectionnerEnseignant(enseignant: EnseignantDto): void {
    this.enseignantSelectionne = enseignant;
    this.resultatsEnseignants = [];
    this.rechercheEnseignant = '';
    this.chargerAffectationsEnseignant();
  }

  changerEnseignant(): void {
    this.enseignantSelectionne = null;
    this.affectationsEnseignant = [];
  }

  chargerAffectationsEnseignant(): void {
    if (!this.enseignantSelectionne || !this.anneeScolaireActiveId) return;
    this.chargementAffectations = true;
    this.choisies.clear();
    this.affectationEnseignantService.findByEnseignant(this.enseignantSelectionne.id, this.anneeScolaireActiveId).subscribe({
      next: (affectations) => {
        this.affectationsEnseignant = affectations;
        this.chargementAffectations = false;
      },
      error: () => {
        this.erreur = "Impossible de charger les affectations de l'enseignant.";
        this.chargementAffectations = false;
      },
    });
  }

  ajouterAffectation(): void {
    if (!this.enseignantSelectionne || !this.nouvelleClasseId || !this.nouvelleMatiereId) return;
    if (!this.nouveauVolumeHoraire || this.nouveauVolumeHoraire <= 0) {
      Swal.fire({ icon: 'warning', title: 'Volume horaire invalide', text: 'Le volume horaire doit être supérieur à 0.' });
      return;
    }
    this.enregistrementEnCours = true;
    this.affectationEnseignantService
      .affecter({
        enseignantId: this.enseignantSelectionne.id,
        classeId: this.nouvelleClasseId,
        matiereId: this.nouvelleMatiereId,
        anneeScolaireId: this.anneeScolaireActiveId,
        volumeHoraire: this.nouveauVolumeHoraire,
      })
      .subscribe({
        next: () => {
          this.enregistrementEnCours = false;
          this.nouvelleClasseId = '';
          this.nouvelleMatiereId = '';
          this.nouveauVolumeHoraire = 1;
          this.chargerAffectationsEnseignant();
          Swal.fire({ icon: 'success', title: 'Affectation ajoutée', timer: 1500, showConfirmButton: false });
        },
        error: (err) => {
          this.enregistrementEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'affectation a échoué." });
        },
      });
  }

  supprimerAffectation(affectation: AffectationEnseignantDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Retirer cette affectation ?',
      showCancelButton: true,
      confirmButtonText: 'Retirer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.affectationEnseignantService.delete(affectation.id).subscribe({
        next: () => this.chargerAffectationsEnseignant(),
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
      });
    });
  }

  cocher(id: string): void {
    if (!this.choisies.delete(id)) this.choisies.add(id);
  }

  classesReunies(a: AffectationEnseignantDto): string {
    return this.affectationsEnseignant.filter((x) => x.id !== a.id && x.codeRegroupement === a.codeRegroupement && x.matiereId === a.matiereId).map((x) => this.nomClasse(x.classeId)).join(', ');
  }

  /** Maître unique : toutes les matières de la classe ; deux classes choisies forment une classe jumelée. */
  confierUneClasse(): void {
    const e = this.enseignantSelectionne;
    if (!e) return;
    const cases = document.createElement('div');
    cases.className = 'text-start';
    cases.style.columns = '2';
    this.classes.forEach((c) => {
      const ligne = document.createElement('label'), coche = document.createElement('input');
      ligne.className = 'd-block';
      coche.type = 'checkbox';
      coche.value = c.id;
      ligne.append(coche, ` ${c.nom}`);
      cases.append(ligne);
    });
    const texte = document.createElement('p');
    texte.textContent = "Toutes les matières libres lui sont données. Cochez deux classes s'il les fait ensemble, dans la même salle.";
    const corps = document.createElement('div');
    corps.append(texte, cases);
    executer(
      from(Swal.fire<string[]>({
        title: `Confier une classe à ${e.prenom} ${e.nom}`, html: corps, showCancelButton: true, confirmButtonText: 'Confier', cancelButtonText: 'Annuler',
        preConfirm: () => {
          const ids = Array.from(cases.querySelectorAll<HTMLInputElement>('input:checked')).map((x) => x.value);
          return ids.length ? ids : (Swal.showValidationMessage('Choisissez une classe.'), false);
        },
      })).pipe(filter((r) => r.isConfirmed), switchMap((r) => this.vieClasses.confier(e.id, r.value as string[]))),
      (r) => {
        this.chargerAffectationsEnseignant();
        Swal.fire({ icon: 'success', title: `${r.affectations} matière(s) confiée(s)`, text: r.dejaPrises.length ? `Gardées par un autre enseignant : ${r.dejaPrises.join(' ; ')}.` : '' });
      }
    );
  }

  reunir(): void {
    executer(this.vieClasses.reunir([...this.choisies]), () => {
      this.chargerAffectationsEnseignant();
      Swal.fire({ icon: 'success', title: 'Classes réunies', text: "Elles suivront ce cours ensemble dans le prochain emploi du temps." });
    });
  }

  separer(a: AffectationEnseignantDto): void {
    executer(this.vieClasses.separer(a.id), () => this.chargerAffectationsEnseignant());
  }

  remplacer(a: AffectationEnseignantDto): void {
    executer(
      this.enseignantService.findAll({ size: 200 }).pipe(
        map((p) => p.content.filter((e) => e.statut === 'ACTIF' && e.id !== a.enseignantId).sort((x, y) => x.nom.localeCompare(y.nom, 'fr'))),
        switchMap((liste) => from(Swal.fire<string>({
          title: `Qui prend ${this.libelleMatiere(a.matiereId)} en ${this.nomClasse(a.classeId)} ?`, input: 'select', inputOptions: new Map(liste.map((e) => [e.id, `${e.nom} ${e.prenom}`])), inputPlaceholder: 'Choisir un enseignant',
          showCancelButton: true, confirmButtonText: 'Changer', cancelButtonText: 'Annuler', inputValidator: (v) => (v ? null : 'Choisissez un enseignant.'),
        }))),
        filter((r) => r.isConfirmed),
        switchMap((r) => this.vieClasses.remplacer(a.id, r.value as string))
      ),
      (r) => {
        this.chargerAffectationsEnseignant();
        if (this.classeFiltre) this.changerClasseFiltre();
        Swal.fire(r.publie ? { icon: 'success', title: 'Enseignant changé', text: "L'emploi du temps suit déjà." }
          : { icon: 'info', title: 'Enseignant changé', text: "Le nouvel enseignant n'est pas libre à toutes ces heures. Un projet d'emploi du temps attend vos corrections." });
      }
    );
  }

  // ---------- Par classe ----------

  changerClasseFiltre(): void {
    if (!this.classeFiltre || !this.anneeScolaireActiveId) {
      this.affectationsClasse = [];
      return;
    }
    this.chargementAffectationsClasse = true;
    this.affectationEnseignantService.findByClasse(this.classeFiltre, this.anneeScolaireActiveId).subscribe({
      next: (affectations) => {
        this.affectationsClasse = affectations;
        this.chargementAffectationsClasse = false;
        this.chargerEnseignantsManquants();
      },
      error: () => {
        this.erreur = 'Impossible de charger les affectations de cette classe.';
        this.chargementAffectationsClasse = false;
      },
    });
  }

  private chargerEnseignantsManquants(): void {
    const idsAcharger = [...new Set(this.affectationsClasse.map((a) => a.enseignantId))].filter(
      (id) => !this.enseignantsParId[id]
    );
    idsAcharger.forEach((id) => {
      this.enseignantService.findById(id).subscribe({ next: (e) => (this.enseignantsParId[id] = e) });
    });
  }

  nomEnseignant(enseignantId: string): string {
    const enseignant = this.enseignantsParId[enseignantId];
    return enseignant ? `${enseignant.prenom} ${enseignant.nom}` : '...';
  }

  initiales(prenom?: string, nom?: string): string {
    return `${prenom?.[0] ?? ''}${nom?.[0] ?? ''}`.toUpperCase();
  }

  initialesEnseignant(enseignantId: string): string {
    const enseignant = this.enseignantsParId[enseignantId];
    return enseignant ? this.initiales(enseignant.prenom, enseignant.nom) : '...';
  }
}

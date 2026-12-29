import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem } from '@ng-bootstrap/ng-bootstrap';
import {
  AnneeScolaireService,
  AuthService,
  ClasseDto,
  ClasseService,
  CompteursDossiersDto,
  DecisionFinAnneeDto,
  DecisionFinAnneeService,
  DroitsEcoleService,
  EleveDto,
  EleveService,
  InscriptionDto,
  InscriptionService,
  NiveauDto,
  NiveauService,
  Role,
  SiDroitEcoleDirective,
  TypeDecision,
  TypeInscription,
  TYPES_INSCRIPTION,
  VieClassesService,
  estCoupure,
  executer,
} from '@core';
import { changerDeClasse } from '../../partage/changer-classe';
import { StatutDossierComponent } from '../../partage/statut-dossier.component';
import Swal from 'sweetalert2';
import { FichesGardeesComponent } from '../sans-internet/fiches-gardees.component';

@Component({
  selector: 'app-inscription-list',
  imports: [FichesGardeesComponent, SiDroitEcoleDirective, CommonModule, FormsModule, RouterLink, FeatherModule, NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem, StatutDossierComponent],
  templateUrl: './inscription-list.component.html',
  styleUrls: ['./inscription-list.component.scss'],
})
export class InscriptionListComponent implements OnInit {
  ongletActif: 'par-classe' | 'reinscription' = 'par-classe';

  classes: ClasseDto[] = [];
  classeSelectionneeId = '';
  inscriptions: InscriptionDto[] = [];
  elevesParId: Record<string, EleveDto> = {};

  chargementClasses = true;
  chargementInscriptions = false;
  erreur = '';
  /** Vide pour un enseignant, qui n'a pas accès à la file. */
  compteurs: CompteursDossiersDto | null = null;
  readonly types = TYPES_INSCRIPTION;

  private anneeScolaireActiveId = '';

  // --- Campagne de réinscription (INS-04) ---
  niveaux: NiveauDto[] = [];
  aReinscrire: DecisionFinAnneeDto[] = [];
  classeChoisieParDecision: Record<string, string> = {};
  chargementReinscription = false;
  reinscriptionEnCours: string | null = null;

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private eleveService: EleveService,
    private niveauService: NiveauService,
    private inscriptionService: InscriptionService,
    private vieClasses: VieClassesService,
    private decisionFinAnneeService: DecisionFinAnneeService,
    private authService: AuthService,
    private droits: DroitsEcoleService,
  ) {}

  ngOnInit(): void {
    if (this.droits.peut('INSCRIRE')) this.inscriptionService.compteurs().subscribe({ next: (c) => (this.compteurs = c), error: () => undefined });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireActiveId = annee.id;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => {
            this.classes = page.content;
            this.chargementClasses = false;
          },
          error: () => {
            this.erreur = 'Impossible de charger les classes.';
            this.chargementClasses = false;
          },
        });
      },
      error: (e: Error) => {
        this.erreur = estCoupure(e) ? 'La liste des inscriptions s’affiche seulement avec internet.' : "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementClasses = false;
      },
    });
  }

  verOnglet(onglet: 'par-classe' | 'reinscription'): void {
    this.ongletActif = onglet;
    if (onglet === 'reinscription' && !this.niveaux.length && !this.chargementReinscription) {
      this.chargerAReinscrire();
    }
  }

  // ---------- Campagne de réinscription ----------

  chargerAReinscrire(): void {
    if (!this.anneeScolaireActiveId) return;
    this.chargementReinscription = true;

    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });

    this.decisionFinAnneeService.findAReinscrire(this.anneeScolaireActiveId).subscribe({
      next: (decisions) => {
        this.aReinscrire = decisions;
        this.chargementReinscription = false;
        const idsAcharger = [...new Set(decisions.map((d) => d.eleveId))].filter((id) => !this.elevesParId[id]);
        idsAcharger.forEach((id) => {
          this.eleveService.findById(id).subscribe({ next: (eleve) => (this.elevesParId[id] = eleve) });
        });
      },
      error: () => {
        this.chargementReinscription = false;
        this.erreur = 'Impossible de charger la liste des élèves à réinscrire.';
      },
    });
  }

  libelleNiveau(niveauId: string | null): string {
    if (!niveauId) return '-';
    return this.niveaux.find((n) => n.id === niveauId)?.libelle ?? '-';
  }

  classesPourDecision(decision: DecisionFinAnneeDto): ClasseDto[] {
    return this.classes.filter((c) => c.niveauId === decision.niveauValideId);
  }

  reinscrire(decision: DecisionFinAnneeDto): void {
    const classeId = this.classeChoisieParDecision[decision.id];
    if (!classeId) return;

    const type = decision.typeDecision === TypeDecision.REDOUBLEMENT
      ? TypeInscription.REDOUBLEMENT
      : TypeInscription.REINSCRIPTION;

    this.reinscriptionEnCours = decision.id;
    this.inscriptionService.inscrire(decision.eleveId, classeId, type).subscribe({
      next: () => {
        this.reinscriptionEnCours = null;
        this.aReinscrire = this.aReinscrire.filter((d) => d.id !== decision.id);
        Swal.fire({ icon: 'success', title: 'Élève réinscrit', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        this.reinscriptionEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La réinscription a échoué.' });
      },
    });
  }

  changerClasse(): void {
    if (!this.classeSelectionneeId) {
      this.inscriptions = [];
      return;
    }
    this.chargementInscriptions = true;
    this.inscriptionService.findByClasse(this.classeSelectionneeId, { size: 100 }).subscribe({
      next: (page) => {
        this.inscriptions = page.content;
        this.chargerElevesManquants();
        this.chargementInscriptions = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les inscriptions de cette classe.';
        this.chargementInscriptions = false;
      },
    });
  }

  private chargerElevesManquants(): void {
    const idsAcharger = [...new Set(this.inscriptions.map((i) => i.eleveId))].filter(
      (id) => !this.elevesParId[id]
    );
    idsAcharger.forEach((id) => {
      this.eleveService.findById(id).subscribe({
        next: (eleve) => (this.elevesParId[id] = eleve),
      });
    });
  }

  nomEleve(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    return eleve ? `${eleve.prenom} ${eleve.nom} (${eleve.matricule})` : '...';
  }

  nomCompletEleve(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    return eleve ? `${eleve.prenom} ${eleve.nom}` : '...';
  }

  matriculeEleve(eleveId: string): string {
    return this.elevesParId[eleveId]?.matricule ?? '';
  }

  initialesEleve(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    if (!eleve) return '…';
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  transferer(inscription: InscriptionDto): void {
    executer(changerDeClasse(this.vieClasses, inscription, this.nomCompletEleve(inscription.eleveId), this.classes, this.authService.sessionValue?.role === Role.ADMINISTRATEUR), () => {
      this.changerClasse();
      Swal.fire({ icon: 'success', title: 'Élève changé de classe', timer: 1500, showConfirmButton: false });
    });
  }

  supprimer(inscription: InscriptionDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cette inscription ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.inscriptionService.delete(inscription.id).subscribe({
        next: () => this.changerClasse(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}

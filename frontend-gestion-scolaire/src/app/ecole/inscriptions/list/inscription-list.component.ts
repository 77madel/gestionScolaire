import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem } from '@ng-bootstrap/ng-bootstrap';
import {
  AnneeScolaireService,
  AuthService,
  CarteEleveService,
  ClasseService,
  ClasseDto,
  DecisionFinAnneeDto,
  DecisionFinAnneeService,
  EleveService,
  EleveDto,
  InscriptionService,
  InscriptionDto,
  JournalAuditDto,
  JournalAuditService,
  NiveauDto,
  NiveauService,
  TypeDecision,
  TypeInscription,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-inscription-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule, NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem],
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
  validationEnCours: string | null = null;
  erreur = '';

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
    private decisionFinAnneeService: DecisionFinAnneeService,
    private carteEleveService: CarteEleveService,
    private authService: AuthService,
    private journalAuditService: JournalAuditService
  ) {}

  ngOnInit(): void {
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
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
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

  libelleType(type: TypeInscription): string {
    switch (type) {
      case TypeInscription.NOUVELLE: return 'Nouvelle inscription';
      case TypeInscription.REINSCRIPTION: return 'Réinscription';
      case TypeInscription.REDOUBLEMENT: return 'Redoublement';
      default: return type;
    }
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

  valider(inscription: InscriptionDto): void {
    Swal.fire({
      icon: 'warning',
      title: "Valider ce dossier d'inscription ?",
      text: 'La carte scolaire sera générée automatiquement.',
      showCancelButton: true,
      confirmButtonText: 'Valider',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.validationEnCours = inscription.id;
      this.inscriptionService.valider(inscription.id).subscribe({
        next: (carte) => {
          this.validationEnCours = null;
          this.changerClasse();
          Swal.fire({
            icon: 'success',
            title: 'Dossier validé, carte générée.',
            text: 'Télécharger la carte maintenant ?',
            showCancelButton: true,
            confirmButtonText: 'Télécharger',
            cancelButtonText: 'Plus tard',
          }).then((resultTelechargement) => {
            if (!resultTelechargement.isConfirmed) return;
            const eleve = this.elevesParId[inscription.eleveId];
            this.carteEleveService.telecharger(carte.id, `carte-${eleve?.matricule ?? carte.id}.pdf`);
          });
        },
        error: (err) => {
          this.validationEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La validation a échoué.' });
        },
      });
    });
  }

  marquerIncomplet(inscription: InscriptionDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Marquer ce dossier comme incomplet',
      input: 'text',
      inputLabel: 'Motif (ex. pièce justificative manquante)',
      inputPlaceholder: 'Motif...',
      showCancelButton: true,
      confirmButtonText: 'Marquer incomplet',
      cancelButtonText: 'Annuler',
      inputValidator: (valeur) => (!valeur ? 'Le motif est requis.' : undefined),
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.inscriptionService.marquerIncomplet(inscription.id, result.value).subscribe({
        next: () => {
          this.changerClasse();
          Swal.fire({ icon: 'success', title: 'Dossier marqué incomplet', timer: 1500, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'opération a échoué." }),
      });
    });
  }

  rejeter(inscription: InscriptionDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Rejeter ce dossier ?',
      input: 'text',
      inputLabel: 'Motif du rejet',
      inputPlaceholder: 'Motif...',
      showCancelButton: true,
      confirmButtonText: 'Rejeter',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
      inputValidator: (valeur) => (!valeur ? 'Le motif est requis.' : undefined),
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.inscriptionService.rejeter(inscription.id, result.value).subscribe({
        next: () => {
          this.changerClasse();
          Swal.fire({ icon: 'success', title: 'Dossier rejeté', timer: 1500, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'opération a échoué." }),
      });
    });
  }

  /** Transfert de classe en cours d'année, tracé dans le journal d'audit - cf. CLS-03. */
  transferer(inscription: InscriptionDto): void {
    const autresClasses = this.classes.filter((c) => c.id !== inscription.classeId);
    if (!autresClasses.length) {
      Swal.fire({ icon: 'info', title: 'Aucune autre classe disponible', text: "Il n'y a pas d'autre classe pour cette année scolaire." });
      return;
    }

    Swal.fire({
      title: 'Transférer vers une autre classe',
      html: `
        <div class="text-start">
          <label class="form-label">Nouvelle classe *</label>
          <select id="swal-classe" class="form-select mb-2">
            <option value="" disabled selected>Choisir une classe</option>
            ${autresClasses.map((c) => `<option value="${c.id}">${c.nom}</option>`).join('')}
          </select>
          <label class="form-label">Motif (optionnel)</label>
          <input id="swal-motif" type="text" class="form-control" placeholder="Ex. rapprochement familial, effectif...">
        </div>`,
      showCancelButton: true,
      confirmButtonText: 'Transférer',
      cancelButtonText: 'Annuler',
      preConfirm: () => {
        const classeId = (document.getElementById('swal-classe') as HTMLSelectElement)?.value;
        const motif = (document.getElementById('swal-motif') as HTMLInputElement)?.value;
        if (!classeId) {
          Swal.showValidationMessage('Veuillez choisir une classe.');
          return false;
        }
        return { classeId, motif };
      },
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      const utilisateurId = this.authService.sessionValue?.userId;
      if (!utilisateurId) return;
      this.inscriptionService.transferer(inscription.id, result.value.classeId, utilisateurId, result.value.motif || undefined).subscribe({
        next: () => {
          this.changerClasse();
          Swal.fire({ icon: 'success', title: 'Élève transféré', timer: 1200, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'Le transfert a échoué.' }),
      });
    });
  }

  /** Historique des transferts de classe de cette inscription - cf. CLS-03. */
  voirHistoriqueTransferts(inscription: InscriptionDto): void {
    this.journalAuditService.findByEntite('Inscription', inscription.id, { size: 50 }).subscribe({
      next: (page) => {
        const entrees = page.content.filter((j) => j.action === 'TRANSFERT_CLASSE');
        if (!entrees.length) {
          Swal.fire({ icon: 'info', title: 'Aucun transfert', text: "Cette inscription n'a fait l'objet d'aucun transfert de classe." });
          return;
        }

        const ligneHtml = (j: JournalAuditDto) => `
          <tr>
            <td>${new Date(j.dateAction).toLocaleString('fr-FR')}</td>
            <td>${j.ancienneValeur ?? '-'}</td>
            <td>${j.nouvelleValeur ?? '-'}</td>
          </tr>`;

        Swal.fire({
          title: 'Historique des transferts de classe',
          width: 600,
          html: `
            <div class="table-responsive text-start">
              <table class="table table-sm">
                <thead><tr><th>Date</th><th>Ancienne classe</th><th>Nouvelle classe</th></tr></thead>
                <tbody>${entrees.map(ligneHtml).join('')}</tbody>
              </table>
            </div>`,
          confirmButtonText: 'Fermer',
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "Impossible de charger l'historique (réservé à l'administration)." }),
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

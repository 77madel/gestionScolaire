import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AuthService,
  DemandeTransfertEleveDto,
  DemandeTransfertEleveService,
  EleveDto,
  EleveService,
  EtablissementAnnuaireDto,
  EtablissementService,
  StatutDemandeTransfert,
  StatutScolarite,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-transfert-eleve-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './transfert-eleve-list.component.html',
  styleUrls: ['./transfert-eleve-list.component.scss'],
})
export class TransfertEleveListComponent implements OnInit {
  readonly StatutDemandeTransfert = StatutDemandeTransfert;

  annuaire: EtablissementAnnuaireDto[] = [];
  /** Destinations possibles pour l'élève choisi : établissements qui accueillent son cycle. */
  destinations: EtablissementAnnuaireDto[] = [];

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  etablissementDestinationId = '';
  motif = '';
  propositionEnCours = false;
  erreurProposition = '';

  sortantes: DemandeTransfertEleveDto[] = [];
  entrantes: DemandeTransfertEleveDto[] = [];
  chargement = false;

  constructor(
    private eleveService: EleveService,
    private etablissementService: EtablissementService,
    private demandeTransfertEleveService: DemandeTransfertEleveService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.etablissementService.annuaire().subscribe({ next: (a) => (this.annuaire = a) });
    this.charger();
  }

  nomEtablissement(id: string): string {
    return this.annuaire.find((e) => e.id === id)?.nom ?? id;
  }

  charger(): void {
    this.chargement = true;
    this.demandeTransfertEleveService.sortantes().subscribe({
      next: (demandes) => {
        this.sortantes = demandes;
        this.chargement = false;
      },
      error: () => (this.chargement = false),
    });
    this.demandeTransfertEleveService.entrantes().subscribe({ next: (demandes) => (this.entrantes = demandes) });
  }

  initiales(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.rechercheEnCours = true;
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => {
        // Un élève déjà sorti ne peut pas faire l'objet d'une nouvelle proposition de transfert
        // (refusé côté serveur) - exclu ici pour ne pas laisser l'utilisateur remplir le formulaire pour rien.
        this.resultatsEleves = page.content.filter((e) => e.statutScolarite !== StatutScolarite.SORTI);
        this.rechercheEnCours = false;
      },
      error: () => (this.rechercheEnCours = false),
    });
  }

  selectionnerEleve(eleve: EleveDto): void {
    this.eleveSelectionne = eleve;
    this.resultatsEleves = [];
    this.rechercheEleve = '';
    this.destinations = [];
    this.etablissementDestinationId = '';
    this.etablissementService.annuaire(eleve.id).subscribe({ next: (d) => (this.destinations = d) });
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
    this.erreurProposition = '';
  }

  proposer(): void {
    if (!this.eleveSelectionne || !this.etablissementDestinationId) return;
    const utilisateurProposantId = this.authService.sessionValue?.userId;
    if (!utilisateurProposantId) {
      this.erreurProposition = 'Session expirée, veuillez vous reconnecter.';
      return;
    }
    this.propositionEnCours = true;
    this.erreurProposition = '';
    this.demandeTransfertEleveService
      .proposer({
        eleveId: this.eleveSelectionne.id,
        etablissementDestinationId: this.etablissementDestinationId,
        motif: this.motif.trim() || undefined,
        utilisateurProposantId,
      })
      .subscribe({
        next: () => {
          this.propositionEnCours = false;
          this.motif = '';
          this.etablissementDestinationId = '';
          this.changerEleve();
          Swal.fire({ icon: 'success', title: 'Transfert proposé' });
          this.charger();
        },
        error: (err) => {
          this.propositionEnCours = false;
          this.erreurProposition = err?.error?.message || 'La proposition de transfert a échoué.';
        },
      });
  }

  accepter(demande: DemandeTransfertEleveDto): void {
    const utilisateurTraitantId = this.authService.sessionValue?.userId;
    if (!utilisateurTraitantId) return;
    Swal.fire({
      icon: 'warning',
      title: `Accepter le transfert de ${demande.prenom} ${demande.nom} ?`,
      text: 'Un nouveau dossier élève sera créé dans votre établissement.',
      showCancelButton: true,
      confirmButtonText: 'Accepter',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.demandeTransfertEleveService.accepter(demande.id, utilisateurTraitantId).subscribe({
        next: () => {
          Swal.fire({ icon: 'success', title: 'Transfert accepté' });
          this.charger();
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'acceptation a échoué." }),
      });
    });
  }

  annuler(demande: DemandeTransfertEleveDto): void {
    const utilisateurAnnulantId = this.authService.sessionValue?.userId;
    if (!utilisateurAnnulantId) return;
    Swal.fire({
      icon: 'warning',
      title: `Annuler la demande de transfert de ${demande.prenom} ${demande.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Annuler la demande',
      cancelButtonText: 'Retour',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.demandeTransfertEleveService.annuler(demande.id, utilisateurAnnulantId).subscribe({
        next: () => {
          Swal.fire({ icon: 'success', title: 'Demande annulée' });
          this.charger();
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'annulation a échoué." }),
      });
    });
  }

  refuser(demande: DemandeTransfertEleveDto): void {
    const utilisateurTraitantId = this.authService.sessionValue?.userId;
    if (!utilisateurTraitantId) return;
    Swal.fire({
      icon: 'warning',
      title: `Refuser le transfert de ${demande.prenom} ${demande.nom} ?`,
      input: 'text',
      inputPlaceholder: 'Motif du refus (facultatif)',
      showCancelButton: true,
      confirmButtonText: 'Refuser',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.demandeTransfertEleveService.refuser(demande.id, utilisateurTraitantId, result.value || undefined).subscribe({
        next: () => {
          Swal.fire({ icon: 'success', title: 'Transfert refusé' });
          this.charger();
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || 'Le refus a échoué.' }),
      });
    });
  }
}

import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EtablissementResumeDto, EtablissementService, LIBELLES_PROFIL } from '@core';
import Swal from 'sweetalert2';

/** Écran plateforme (rôle SUPER_ADMIN) : inscription et pilotage de tous les établissements. */
@Component({
  selector: 'app-etablissement-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './etablissement-list.component.html',
  styleUrls: ['./etablissement-list.component.scss'],
})
export class EtablissementListComponent implements OnInit {
  etablissements: EtablissementResumeDto[] = [];
  chargement = true;
  erreur = '';
  readonly libellesProfil = LIBELLES_PROFIL;
  actionEnCoursId: string | null = null;

  constructor(private etablissementService: EtablissementService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.etablissementService.listerTous().subscribe({
      next: (etablissements) => {
        this.etablissements = etablissements;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les établissements.';
        this.chargement = false;
      },
    });
  }

  basculerStatut(etablissement: EtablissementResumeDto): void {
    const action = etablissement.statutActif ? 'désactiver' : 'activer';
    Swal.fire({
      icon: 'warning',
      title: `${action === 'désactiver' ? 'Désactiver' : 'Activer'} ${etablissement.nom} ?`,
      text:
        action === 'désactiver'
          ? 'Tous les comptes de cet établissement seront immédiatement bloqués à la connexion.'
          : 'Les comptes de cet établissement pourront de nouveau se connecter.',
      showCancelButton: true,
      confirmButtonText: action === 'désactiver' ? 'Désactiver' : 'Activer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: action === 'désactiver' ? '#d9534f' : '#2e7d32',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.actionEnCoursId = etablissement.id;
      const operation = etablissement.statutActif
        ? this.etablissementService.desactiver(etablissement.id)
        : this.etablissementService.activer(etablissement.id);
      operation.subscribe({
        next: () => {
          this.actionEnCoursId = null;
          this.charger();
        },
        error: () => {
          this.actionEnCoursId = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: "L'opération a échoué." });
        },
      });
    });
  }

  supprimer(etablissement: EtablissementResumeDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer définitivement ${etablissement.nom} ?`,
      text: 'Cette action est irréversible et supprime toutes les données de cet établissement.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.actionEnCoursId = etablissement.id;
      this.etablissementService.supprimer(etablissement.id).subscribe({
        next: () => {
          this.actionEnCoursId = null;
          this.charger();
        },
        error: () => {
          this.actionEnCoursId = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' });
        },
      });
    });
  }
}

import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem } from '@ng-bootstrap/ng-bootstrap';
import { ExecutionSauvegarde, SauvegardeDto, SauvegardeService } from '@core';
import Swal from 'sweetalert2';

/** Administration des sauvegardes (base + fichiers) - cf. "Sauvegarde & reprise". */
@Component({
  selector: 'app-sauvegarde-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule, NgbDropdown, NgbDropdownToggle, NgbDropdownMenu, NgbDropdownItem],
  templateUrl: './sauvegarde-list.component.html',
  styleUrls: ['./sauvegarde-list.component.scss'],
})
export class SauvegardeListComponent implements OnInit {
  sauvegardes: SauvegardeDto[] = [];
  chargement = true;
  erreur = '';
  declenchementEnCours = false;
  restaurationEnCours: string | null = null;
  essaiEnCours: string | null = null;
  dernierEssai: ExecutionSauvegarde | null = null;

  constructor(private sauvegardeService: SauvegardeService) {}

  ngOnInit(): void {
    this.charger();
    this.sauvegardeService.dernierTest().subscribe({ next: (e) => (this.dernierEssai = e), error: () => undefined });
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.sauvegardeService.lister().subscribe({
      next: (sauvegardes) => {
        this.sauvegardes = sauvegardes;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les sauvegardes.';
        this.chargement = false;
      },
    });
  }

  declencher(): void {
    this.declenchementEnCours = true;
    this.sauvegardeService.declencher().subscribe({
      next: () => {
        this.declenchementEnCours = false;
        Swal.fire({ icon: 'success', title: 'Sauvegarde créée avec succès', timer: 1500, showConfirmButton: false });
        this.charger();
      },
      error: (err) => {
        this.declenchementEnCours = false;
        Swal.fire({
          icon: 'error',
          title: 'Erreur',
          text: err?.message || 'La sauvegarde a échoué.',
        });
      },
    });
  }

  telecharger(sauvegarde: SauvegardeDto): void {
    this.sauvegardeService.telecharger(sauvegarde);
  }

  telechargerFichiers(sauvegarde: SauvegardeDto): void {
    this.sauvegardeService.telechargerFichiers(sauvegarde);
  }

  /** Restaure dans une base temporaire, supprimée ensuite : une sauvegarde jamais relue n'est pas sûre. */
  tester(sauvegarde: SauvegardeDto): void {
    this.essaiEnCours = sauvegarde.horodatage;
    this.sauvegardeService.tester(sauvegarde.horodatage).subscribe({
      next: (essai) => {
        this.essaiEnCours = null;
        this.dernierEssai = essai;
        Swal.fire({ icon: essai.reussie ? 'success' : 'error', title: essai.reussie ? 'Cette sauvegarde se restaure' : 'Restauration impossible', text: essai.message });
      },
      error: (e: Error) => {
        this.essaiEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: e.message || "L'essai a échoué." });
      },
    });
  }

  /**
   * Restauration : la seule action réellement irréversible de toute l'application (écrase les
   * données de TOUS les établissements, base partagée) - confirmation à mot exact plutôt qu'un
   * simple "Êtes-vous sûr ?", contrairement aux autres suppressions de l'appli.
   */
  restaurer(sauvegarde: SauvegardeDto): void {
    const dateLisible = sauvegarde.dateCreation
      ? new Date(sauvegarde.dateCreation).toLocaleString('fr-FR')
      : sauvegarde.horodatage;

    Swal.fire({
      icon: 'warning',
      title: 'Restaurer cette sauvegarde ?',
      html: `
        <p>Cette action va <strong>remplacer les données actuelles de tous les établissements</strong>
        (la base est partagée) par l'état du <strong>${dateLisible}</strong>.</p>
        <p>Un instantané de sécurité de l'état actuel sera créé automatiquement avant toute
        modification, et l'application va redémarrer.</p>
        <p>Pour confirmer, tapez <strong>RESTAURER</strong> ci-dessous :</p>
      `,
      input: 'text',
      inputPlaceholder: 'RESTAURER',
      showCancelButton: true,
      confirmButtonText: 'Restaurer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
      inputValidator: (valeur) => (valeur !== 'RESTAURER' ? 'Tapez exactement RESTAURER pour confirmer.' : undefined),
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.restaurationEnCours = sauvegarde.horodatage;
      this.sauvegardeService.restaurer(sauvegarde.horodatage, result.value).subscribe({
        next: (resultat) => {
          this.restaurationEnCours = null;
          const suite = resultat.redemarrageAutomatique
            ? 'L\'application redémarre automatiquement : rechargez la page dans une dizaine de secondes.'
            : 'L\'application doit être redémarrée manuellement avant de continuer.';
          Swal.fire({
            icon: resultat.succes ? 'success' : 'error',
            title: resultat.succes ? 'Restauration effectuée' : 'Restauration échouée',
            html: `<p>${resultat.message}</p><p>${suite}</p>`,
          });
        },
        error: (err) => {
          this.restaurationEnCours = null;
          Swal.fire({
            icon: 'error',
            title: 'Erreur',
            text: err?.message || 'La restauration a échoué.',
          });
        },
      });
    });
  }

  formatTaille(octets: number | null): string {
    if (octets === null) return '—';
    if (octets < 1024) return `${octets} o`;
    if (octets < 1024 * 1024) return `${(octets / 1024).toFixed(1)} Ko`;
    return `${(octets / (1024 * 1024)).toFixed(1)} Mo`;
  }
}

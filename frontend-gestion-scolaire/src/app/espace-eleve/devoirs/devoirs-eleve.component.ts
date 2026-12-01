import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { DevoirEleveDto, EspaceEleveDevoirService, StatutSoumission } from '@core';

interface LigneDevoir {
  devoir: DevoirEleveDto;
  fichier: File | null;
  enregistrement: boolean;
  erreur: string;
}

/** Espace élève "Devoirs" : devoirs de la classe de l'élève connecté, dépôt/re-dépôt de réponse. */
@Component({
  selector: 'app-devoirs-eleve',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './devoirs-eleve.component.html',
  styleUrls: ['./devoirs-eleve.component.scss'],
})
export class DevoirsEleveComponent implements OnInit {
  readonly StatutSoumission = StatutSoumission;

  chargement = true;
  erreur = '';
  lignes: LigneDevoir[] = [];

  constructor(private espaceEleveDevoirService: EspaceEleveDevoirService) {}

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    this.chargement = true;
    this.espaceEleveDevoirService.findMesDevoirs().subscribe({
      next: (devoirs) => {
        this.lignes = devoirs.map((devoir) => ({ devoir, fichier: null, enregistrement: false, erreur: '' }));
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger vos devoirs.';
        this.chargement = false;
      },
    });
  }

  estEnRetard(devoir: DevoirEleveDto): boolean {
    return !!devoir.dateLimite && !devoir.soumissionId && new Date(devoir.dateLimite).getTime() < Date.now();
  }

  fichierSelectionne(event: Event, ligne: LigneDevoir): void {
    const input = event.target as HTMLInputElement;
    ligne.fichier = input.files?.[0] ?? null;
  }

  soumettre(ligne: LigneDevoir): void {
    if (!ligne.fichier) {
      ligne.erreur = 'Veuillez choisir un fichier.';
      return;
    }
    ligne.enregistrement = true;
    ligne.erreur = '';
    this.espaceEleveDevoirService.soumettre(ligne.devoir.id, ligne.fichier).subscribe({
      next: (maj) => {
        ligne.devoir = maj;
        ligne.fichier = null;
        ligne.enregistrement = false;
      },
      error: (err) => {
        ligne.enregistrement = false;
        ligne.erreur = err?.message || 'La soumission a échoué.';
      },
    });
  }

  voirConsigne(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.voirConsigne(devoir);
  }

  telechargerConsigne(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.telechargerConsigne(devoir);
  }

  voirReponse(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.voirReponse(devoir);
  }

  telechargerReponse(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.telechargerReponse(devoir);
  }

  voirCorrige(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.voirCorrige(devoir);
  }

  telechargerCorrige(devoir: DevoirEleveDto): void {
    this.espaceEleveDevoirService.telechargerCorrige(devoir);
  }
}

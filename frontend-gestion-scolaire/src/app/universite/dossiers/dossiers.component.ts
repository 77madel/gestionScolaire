import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { executer } from '../confirmation';
import { EtatDossier, PageDossiersDto, ReglageDossierDto, etiquetteDossier } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Recherche d'un étudiant et, pour la direction, règles de tenue des dossiers (EF-DOS-01). */
@Component({
  selector: 'app-dossiers',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './dossiers.component.html',
  styleUrls: ['../universite.scss'],
})
export class DossiersComponent implements OnInit {
  liste: PageDossiersDto | null = null;
  recherche = '';
  etat: EtatDossier | '' = '';
  page = 0;
  reglage: ReglageDossierDto | null = null;
  envoi = false;
  erreur = '';
  readonly etiquette = etiquetteDossier;
  /** Une réponse arrivée après une autre recherche est ignorée. */
  private demande = 0;

  constructor(private service: DossiersService, private auth: AuthService) {}

  ngOnInit(): void {
    this.charger();
    if (this.auth.sessionValue?.role === Role.ADMINISTRATEUR) {
      this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: () => undefined });
    }
  }

  chercher(): void {
    this.page = 0;
    this.charger();
  }

  aller(pas: number): void {
    this.page += pas;
    this.charger();
  }

  regler(): void {
    this.envoi = true;
    executer(this.service.regler(this.reglage!).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  private charger(): void {
    const demande = ++this.demande;
    this.erreur = '';
    this.service.chercher(this.recherche.trim(), this.etat, this.page).subscribe({
      next: (l) => demande === this.demande && (this.liste = l),
      error: (e: Error) => demande === this.demande && (this.erreur = e.message),
    });
  }
}

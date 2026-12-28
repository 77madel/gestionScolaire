import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { confirmer, executer } from '../confirmation';
import { SessionDto, nomRole } from './securite.model';
import { SecuriteService } from './securite.service';

/** Comptes connectés en ce moment ; la direction peut en fermer un. */
@Component({
  selector: 'app-sessions',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Sessions ouvertes</h5></li>
        <li class="breadcrumb-item"><a routerLink="/universite/securite">Sécurité</a></li>
        <li class="breadcrumb-item"><a routerLink="/universite/journal">Journal des actions</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (sessions; as liste) {
          <div class="carte-arrondie">
            <p class="text-muted">Un compte n'est connecté que sur un appareil à la fois. Fermer une session l'arrête tout de suite ; la personne peut se reconnecter avec son mot de passe.</p>
            <div class="table-responsive">
              <table class="table table-universite align-middle mb-0">
                <thead><tr><th>Nom</th><th>Rôle</th><th>Connecté depuis</th><th>Appareil</th><th>Adresse</th><th></th></tr></thead>
                <tbody>
                  @for (s of liste; track s.utilisateurId) {
                    <tr>
                      <td>{{ s.nom }}<br><small class="text-muted">{{ s.login }}</small></td>
                      <td>{{ nomRole(s.role) }}</td>
                      <td>{{ s.ouverteLe ? (s.ouverteLe | date: 'dd/MM/yyyy HH:mm') : '-' }}</td>
                      <td>{{ s.appareil || 'Inconnu' }}</td>
                      <td>{{ s.adresse || '-' }}</td>
                      <td class="text-end">
                        @if (s.moi) { <span class="badge-statut badge-statut--bleu">Votre session</span> }
                        @else { <button type="button" class="btn-pill btn-pill--contour" (click)="fermer(s)">Fermer</button> }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class SessionsComponent implements OnInit {
  readonly nomRole = nomRole;
  sessions: SessionDto[] | null = null;
  erreur = '';

  constructor(private service: SecuriteService) {}

  ngOnInit(): void {
    this.service.sessions().subscribe({ next: (s) => (this.sessions = s), error: (e: Error) => (this.erreur = e.message) });
  }

  fermer(session: SessionDto): void {
    confirmer(`Fermer la session de ${session.nom} ?`, 'Fermer la session', 'Ce qui n’est pas encore enregistré sur son écran sera perdu.')
      .subscribe(() => executer(this.service.fermer(session.utilisateurId), (s) => (this.sessions = s)));
  }
}

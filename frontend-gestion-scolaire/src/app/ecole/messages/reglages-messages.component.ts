import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EtatMessagesDto, FORMULAIRE, MessagesEcoleService, ModeleMessageDto, ReglageMessagesDto, confirmer, executer } from '@core';
import Swal from 'sweetalert2';
import { ModeleMessageComponent } from './modele-message.component';
import { OngletsMessagesComponent } from './onglets-messages.component';

/** Budget, WhatsApp et textes : la direction choisit, et voit ce qui est prêt. */
@Component({
  selector: 'app-reglages-messages',
  imports: [FORMULAIRE, DecimalPipe, RouterLink, OngletsMessagesComponent, ModeleMessageComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Messages</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Réglages</li>
      </ul>
      <div class="section-body">
        <app-onglets-messages />
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (etat; as e) {
          <div class="row">
            <div class="col-lg-6 mb-3"><form class="carte-arrondie h-100" (ngSubmit)="enregistrer(e.reglage)">
              <h6>Budget du mois</h6>
              <p class="mb-1"><strong>{{ e.depense | number }} F CFA</strong> dépensés{{ e.reglage.plafond ? ' sur ' + (e.reglage.plafond | number) : '' }}</p>
              @if (e.reglage.plafond; as p) { <progress class="w-100 mb-3" [value]="e.depense" [max]="p" [attr.aria-label]="'Budget dépensé : ' + e.depense + ' sur ' + p"></progress> }
              <div class="row g-3">
                <div class="col-sm-6"><label class="form-label" for="plafond">Limite par mois (F CFA)</label><input id="plafond" type="number" min="100" step="1" class="form-control champ-arrondi" name="plafond" [(ngModel)]="e.reglage.plafond" placeholder="Aucune limite"></div>
                <div class="col-sm-6"><label class="form-label" for="alerte">Prévenir la direction à (%)</label><input id="alerte" type="number" min="10" max="100" step="1" required class="form-control champ-arrondi" name="alerte" [(ngModel)]="e.reglage.alertePct"></div>
                <div class="col-sm-6"><label class="form-label" for="sms">Prix d'un SMS (F CFA)</label><input id="sms" type="number" min="0" max="1000" step="0.01" required class="form-control champ-arrondi" name="sms" [(ngModel)]="e.reglage.coutSms"></div>
                <div class="col-sm-6"><label class="form-label" for="wa">Prix d'un message WhatsApp (F CFA)</label><input id="wa" type="number" min="0" max="1000" step="0.01" required class="form-control champ-arrondi" name="wa" [(ngModel)]="e.reglage.coutWhatsapp"></div>
              </div>
              <p class="text-muted small mt-2">Mettez les prix de votre contrat. À la limite, seuls l'application et l'e-mail continuent.</p>
              <div class="form-check mb-3"><input class="form-check-input" type="checkbox" id="essai" name="essai" [(ngModel)]="e.reglage.essai"><label class="form-check-label" for="essai">Mode d'essai : les SMS, WhatsApp et e-mails sont préparés mais ne partent pas</label></div>
              <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
            </form></div>
            <div class="col-lg-6 mb-3"><form class="carte-arrondie h-100" (ngSubmit)="enregistrer(e.reglage)">
              <h6>Moyens d'envoi</h6>
              <p class="mb-3">
                <span class="badge-statut badge-statut--{{ e.serveurSms ? 'vert' : 'gris' }}">SMS : {{ e.serveurSms ? 'prêt' : 'contrat à prendre' }}</span>
                <span class="badge-statut ms-1 badge-statut--{{ e.serveurWhatsapp && e.reglage.whatsappNumeroId ? 'vert' : 'gris' }}">WhatsApp : {{ e.serveurWhatsapp ? (e.reglage.whatsappNumeroId ? 'prêt' : 'numéro à donner') : 'compte à ouvrir' }}</span>
                <span class="badge-statut ms-1 badge-statut--{{ e.serveurEmail ? 'vert' : 'gris' }}">E-mail : {{ e.serveurEmail ? 'prêt' : 'à régler sur le serveur' }}</span>
              </p>
              <h6>WhatsApp</h6>
              <p class="text-muted small">Il faut un compte professionnel officiel chez Meta et un numéro réservé à l'école, jamais le WhatsApp personnel de quelqu'un.</p>
              <label class="form-label" for="numero">Identifiant du numéro, donné par Meta</label>
              <input id="numero" inputmode="numeric" pattern="[0-9]{5,40}" class="form-control champ-arrondi mb-3" name="numero" [(ngModel)]="e.reglage.whatsappNumeroId" placeholder="Laissez vide sans WhatsApp">
              <label class="form-label" for="secours">Envoyer un SMS si WhatsApp n'arrive pas après (minutes)</label>
              <input id="secours" type="number" min="5" max="1440" step="1" required class="form-control champ-arrondi nombre mb-3" name="secours" [(ngModel)]="e.reglage.smsSecoursMinutes">
              <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
              @if (e.reglage.whatsappNumeroId) {
                <h6 class="mt-4">Accord des familles</h6>
                <p class="mb-2">{{ e.accords }} famille{{ e.accords > 1 ? 's ont' : ' a' }} dit oui, {{ e.accordsAttendus }} n'{{ e.accordsAttendus > 1 ? 'ont' : 'a' }} pas encore répondu, {{ e.arrets }} ne veu{{ e.arrets > 1 ? 'lent' : 't' }} pas. WhatsApp ne sert que pour celles qui ont dit oui.</p>
                @if (e.sansReponse) { <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="demander(e)">Demander à {{ e.sansReponse }} famille{{ e.sansReponse > 1 ? 's' : '' }}</button> }
              }
            </form></div>
          </div>
        }
        @if (modeles.length) {
          <div class="carte-arrondie">
            <h6>Textes des messages</h6>
            <p class="text-muted small">Les mots entre accolades, comme {{ '{enfant}' }}, sont remplacés pour chaque famille. Si une information manque, la phrase qui la contient n'est pas envoyée.</p>
            @for (m of modeles; track m.type) { <app-modele-message [m]="m" [whatsapp]="!!etat?.reglage?.whatsappNumeroId" (enregistre)="chargerModeles()" /> }
          </div>
        }
      </div>
    </section>
  `,
  styles: ['.nombre { max-width: 140px; } progress { height: 10px; accent-color: var(--ui-primary, #4f46e5); }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesMessagesComponent implements OnInit {
  etat: EtatMessagesDto | null = null;
  modeles: ModeleMessageDto[] = [];
  erreur = '';
  occupe = false;

  constructor(private service: MessagesEcoleService) {}

  ngOnInit(): void {
    this.service.etat().subscribe({ next: (e) => (this.etat = e), error: (e: Error) => (this.erreur = e.message) });
    this.chargerModeles();
  }

  chargerModeles(): void {
    this.service.modeles().subscribe({ next: (m) => (this.modeles = m), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(r: ReglageMessagesDto): void {
    this.occupe = true;
    executer(this.service.regler({ ...r, whatsappNumeroId: r.whatsappNumeroId?.trim() || null }), (e) => {
      this.etat = e;
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  demander(e: EtatMessagesDto): void {
    confirmer(`Demander à ${e.sansReponse} famille${e.sansReponse > 1 ? 's' : ''} ?`, 'Demander', 'Chaque parent reçoit un message WhatsApp et répond OUI pour accepter.').subscribe(() => {
      this.occupe = true;
      executer(this.service.demanderLesAccords(), () => {
        this.occupe = false;
        this.ngOnInit();
      }, () => (this.occupe = false));
    });
  }
}

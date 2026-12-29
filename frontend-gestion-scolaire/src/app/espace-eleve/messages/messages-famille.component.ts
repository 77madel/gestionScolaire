import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MesMessagesDto, MessageRecuDto, MessagesEcoleService, confirmer, executer } from '@core';
import { FeatherModule } from 'angular-feather';
import Swal from 'sweetalert2';
import { jouer } from '../../ecole/messages/modele-message.component';

/** Ce que l'école a écrit au parent, à lire ou à écouter dans sa langue. */
@Component({
  selector: 'app-messages-famille',
  imports: [DatePipe, RouterLink, FeatherModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Messages de l'école</h5></li></ul>
      <div class="section-body">
        <a class="btn-pill btn-pill--contour mb-3" routerLink="/espace-eleve/rendez-vous">Mes rendez-vous avec l'école</a>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (recu; as r) {
          @if (r.whatsappPropose) {
            <div class="carte-arrondie mb-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
              @if (r.whatsappAccord) {
                <span>Vous recevez les messages de l'école sur WhatsApp, au {{ r.numeroWhatsapp }}.</span>
                <button type="button" class="btn-pill btn-pill--contour" (click)="arreter()">Arrêter</button>
              } @else {
                <span>L'école peut aussi vous écrire sur WhatsApp, au {{ r.numeroWhatsapp }}.</span>
                <button type="button" class="btn-pill btn-pill--plein" (click)="accepter()">Accepter</button>
              }
            </div>
          }
          <div class="carte-arrondie">
            @for (m of messages; track m.id) {
              <div class="py-3 border-bottom">
                <div class="d-flex flex-wrap justify-content-between gap-2"><strong>{{ m.objet }}</strong><small class="text-muted">{{ m.le | date: "dd/MM/yyyy 'à' HH:mm" }}</small></div>
                <span class="d-block contenu">{{ m.contenu }}</span>
                @if (m.vocal) { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="ecouter(m)"><i-feather name="volume-2" class="icon-16"></i-feather> Écouter en {{ r.langue }}</button> }
              </div>
            } @empty { <p class="text-muted mb-0">Aucun message pour l'instant.</p> }
            @if (r.suite) { <button type="button" class="btn-pill btn-pill--contour mt-3" (click)="plus()">Voir les plus anciens</button> }
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styles: ['.contenu { white-space: pre-line; overflow-wrap: anywhere; }'],
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class MessagesFamilleComponent implements OnInit {
  recu: MesMessagesDto | null = null;
  messages: MessageRecuDto[] = [];
  erreur = '';
  private page = 0;

  constructor(private service: MessagesEcoleService) {}

  ngOnInit(): void {
    this.plus();
  }

  plus(): void {
    this.service.lesMiens(this.page++).subscribe({
      next: (r) => {
        this.recu = r;
        this.messages = [...this.messages, ...r.messages];
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ecouter(m: MessageRecuDto): void {
    executer(this.service.ecouter(m.type), (son) => jouer(son));
  }

  accepter(): void {
    executer(this.service.whatsapp(true), () => {
      this.recharger();
      Swal.fire({ icon: 'info', title: 'Répondez OUI sur WhatsApp', text: "L'école vous envoie un message sur WhatsApp. Répondez OUI pour confirmer votre numéro." });
    });
  }

  arreter(): void {
    confirmer('Ne plus recevoir de messages sur WhatsApp ?', 'Arrêter', "L'école vous écrira ici, et par SMS si besoin.").subscribe(() => executer(this.service.whatsapp(false), () => this.recharger()));
  }

  private recharger(): void {
    this.page = 0;
    this.messages = [];
    this.plus();
  }
}

import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, finalize, forkJoin } from 'rxjs';
import Swal from 'sweetalert2';
import { confirmer, executer } from '../confirmation';
import { ApercuDto, ModeleDto, ReglageMessageDto } from './messages.model';
import { MessagesService } from './messages.service';

/** Canaux et textes de chaque type de message, avec un aperçu, et limite de SMS (EF-POR-05, EF-POR-08). */
@Component({
  selector: 'app-reglage-messages',
  imports: [FormsModule, RouterLink],
  templateUrl: './reglage-messages.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageMessagesComponent implements OnInit {
  modeles: ModeleDto[] | null = null;
  reglage: ReglageMessageDto | null = null;
  modele: ModeleDto | null = null;
  apercu: ApercuDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: MessagesService) {}

  ngOnInit(): void {
    forkJoin([this.service.modeles(), this.service.reglage()]).subscribe({
      next: ([modeles, reglage]) => {
        this.modeles = modeles;
        this.reglage = reglage;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  canaux(m: ModeleDto): string {
    if (m.type === 'ANNONCE') return 'Choisis à chaque annonce';
    return ['Application', m.parEmail && 'courriel', m.parSms && 'SMS'].filter(Boolean).join(', ');
  }

  /** Mots à écrire entre accolades. */
  mots(m: ModeleDto): string {
    return m.mots.map((x) => `{${x}}`).join(' ');
  }

  ouvrir(m: ModeleDto): void {
    this.modele = { ...m };
    this.apercu = null;
  }

  voir(): void {
    this.lancer(this.service.apercu(this.modele!.type, this.saisie(this.modele!)), (a) => (this.apercu = a));
  }

  enregistrer(): void {
    this.lancer(this.service.enregistrer(this.modele!.type, this.saisie(this.modele!)), (m) => this.remplacer(m));
  }

  retablir(): void {
    confirmer('Reprendre les textes de départ ?', 'Reprendre', this.modele!.libelle).subscribe(() => this.lancer(this.service.retablir(this.modele!.type), (m) => this.remplacer(m)));
  }

  regler(): void {
    // Un champ vidé vaut null : sans limite.
    this.lancer(this.service.regler({ ...this.reglage!, smsPlafond: this.reglage!.smsPlafond ?? null }), (r) => {
      this.reglage = r;
      this.confirmerEnregistrement();
    });
  }

  private saisie({ parEmail, parSms, objet, texte, texteSms }: ModeleDto) {
    return { parEmail, parSms, objet, texte, texteSms };
  }

  private remplacer(modele: ModeleDto): void {
    this.modeles = this.modeles!.map((m) => (m.type === modele.type ? modele : m));
    this.modele = null;
    this.confirmerEnregistrement();
  }

  private confirmerEnregistrement(): void {
    Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}

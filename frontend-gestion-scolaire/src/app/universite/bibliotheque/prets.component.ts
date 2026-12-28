import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { LecteurCourtDto, LecteurDto, PretDto, ReservationDto, RetourDto, SuiviBibliothequeDto, etatPret, etatReservation } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';

/** Guichet : prêter, reprendre, suivre les retards et donner le quitus (EF-BIB-02 à 05). */
@Component({
  selector: 'app-prets',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './prets.component.html',
  styleUrls: ['../universite.scss'],
})
export class PretsComponent implements OnInit {
  suivi: SuiviBibliothequeDto | null = null;
  vue: 'RETARDS' | 'PRETS' | 'RESERVATIONS' = 'PRETS';
  recherche = '';
  texte = '';
  trouves: LecteurCourtDto[] | null = null;
  fiche: LecteurDto | null = null;
  codePret = '';
  codeRetour = '';
  retour: RetourDto | null = null;
  envoi = false;
  erreur = '';
  readonly etat = etatPret;
  readonly etatReservation = etatReservation;

  constructor(readonly service: BibliothequeService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.suivi().subscribe({ next: (s) => (this.suivi = s), error: (e: Error) => (this.erreur = e.message) });
  }

  get retards(): number {
    return (this.suivi?.prets ?? []).filter((p) => p.joursDeRetard > 0 || p.perduLe).length;
  }

  get prets(): PretDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.suivi?.prets ?? []).filter((p) => (this.vue !== 'RETARDS' || p.joursDeRetard > 0 || !!p.perduLe)
      && `${p.titre} ${p.code} ${p.lecteur?.nom} ${p.lecteur?.matricule}`.toLowerCase().includes(mot));
  }

  get reservations(): ReservationDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.suivi?.reservations ?? []).filter((r) => `${r.titre} ${r.lecteur?.nom} ${r.lecteur?.matricule}`.toLowerCase().includes(mot));
  }

  // --- Lecteur ---

  chercher(): void {
    this.fiche = null;
    executer(this.service.lecteurs(this.texte.trim()), (l) => {
      this.trouves = l;
      if (l.length === 1) this.ouvrir(l[0]);
    });
  }

  ouvrir(l: LecteurCourtDto | null): void {
    if (l) executer(this.service.lecteur(l), (f) => this.montrer(f));
  }

  private montrer(f: LecteurDto): void {
    this.fiche = f;
    this.trouves = null;
    this.codePret = '';
  }

  fermer(): void {
    this.fiche = null;
    this.trouves = null;
    this.texte = '';
  }

  // --- Prêts ---

  preter(): void {
    this.agir(this.service.preter(this.codePret, this.fiche!.lecteur));
  }

  rendre(code: string): void {
    this.envoi = true;
    executer(this.service.rendre(code).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.retour = r;
      this.codeRetour = '';
      this.charger();
      if (this.fiche) this.ouvrir(this.fiche.lecteur);
    });
  }

  prolonger(p: PretDto): void {
    this.agir(this.service.prolonger(p.id, false));
  }

  perdre(p: PretDto): void {
    this.agir(confirmer(`Noter « ${p.titre} » perdu ?`, 'Noter perdu', 'Le lecteur le doit toujours : pas de quitus avant qu’il soit rapporté, remplacé ou payé.').pipe(switchMap(() => this.service.noterPerdu(p.id))));
  }

  regler(p: PretDto): void {
    this.agir(demanderTexte('Livre remplacé ou payé ?', 'Enregistrer', 500, 'Remplacé, ou montant et reçu').pipe(switchMap((texte) => this.service.regler(p.id, texte))));
  }

  noterQuitus(donne: boolean): void {
    const f = this.fiche!;
    this.agir(confirmer(donne ? `Donner le quitus à ${f.lecteur.nom} ?` : `Retirer le quitus de ${f.lecteur.nom} ?`, donne ? 'Donner' : 'Retirer', donne ? 'Il ne pourra plus emprunter.' : '')
      .pipe(switchMap(() => this.service.noterQuitus(f.lecteur.id, donne))));
  }

  annuler(r: ReservationDto): void {
    this.envoi = true;
    executer(confirmer(`Annuler la réservation de ${r.lecteur?.nom ?? 'ce lecteur'} ?`, 'Annuler la réservation')
      .pipe(switchMap(() => this.service.annulerReservation(r.id)), finalize(() => (this.envoi = false))), () => {
        this.charger();
        if (this.fiche) this.ouvrir(this.fiche.lecteur);
      });
  }

  private agir(action: Observable<LecteurDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (f) => {
      this.montrer(f);
      this.charger();
    });
  }
}

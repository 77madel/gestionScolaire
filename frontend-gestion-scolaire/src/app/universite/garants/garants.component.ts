import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { confirmer, executer } from '../confirmation';
import { LIBELLES_LIEN_GARANT, LienGarant } from '../scolarite.model';
import { AccordDto, EtudiantGarantDto, GarantDto, GarantSaisieDto, PARTS, decrireAccord } from './garants.model';
import { GarantsService } from './garants.service';

/** Comptes des garants, tenus par la scolarité (EF-POR-03, PR-25). */
@Component({
  selector: 'app-garants',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './garants.component.html',
  styleUrls: ['../universite.scss'],
})
export class GarantsComponent implements OnInit {
  garants: GarantDto[] | null = null;
  recherche = '';
  matricule = '';
  etudiant: EtudiantGarantDto | null = null;
  saisie: GarantSaisieDto | null = null;
  /** Accord écrit en cours de saisie, pour ce garant. */
  modifie = '';
  accord: AccordDto = { resultats: false, paiements: false, absences: false };
  majorite: number | null = null;
  envoi = false;
  erreur = '';
  readonly parts = PARTS;
  readonly liens = LIBELLES_LIEN_GARANT;
  readonly codesLiens = Object.keys(LIBELLES_LIEN_GARANT) as LienGarant[];
  readonly decrire = decrireAccord;

  constructor(private service: GarantsService, private auth: AuthService) {}

  get affiches(): GarantDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.garants ?? []).filter((g) => `${g.etudiant} ${g.matricule} ${g.garant} ${g.email}`.toLowerCase().includes(mot));
  }

  ngOnInit(): void {
    this.service.garants().subscribe({ next: (g) => (this.garants = g), error: (e: Error) => (this.erreur = e.message) });
    if (this.auth.sessionValue?.role === Role.ADMINISTRATEUR) {
      this.service.reglage().subscribe({ next: (r) => (this.majorite = r.majorite), error: () => undefined });
    }
  }

  chercher(): void {
    this.lancer(this.service.etudiant(this.matricule.trim()), (e) => {
      this.etudiant = e;
      const [prenom, ...nom] = (e.garantNom ?? '').trim().split(/\s+/);
      this.saisie = {
        matricule: e.matricule, prenom, nom: nom.join(' '), lien: e.garantLien, telephone: e.garantTelephone ?? '', email: '',
        accord: { resultats: false, paiements: false, absences: false },
      };
    });
  }

  fermer(): void {
    this.saisie = null;
    this.etudiant = null;
    this.matricule = '';
  }

  creer(): void {
    this.lancer(this.service.creer(this.saisie!), (g) => {
      this.garants = [g, ...(this.garants ?? [])];
      this.fermer();
      Swal.fire({ icon: 'success', title: 'Garant relié', text: g.active ? `${g.garant} retrouve cet étudiant dans son compte.` : `Un courriel part à ${g.email} avec un lien pour choisir son mot de passe.` });
    });
  }

  modifier(garant: GarantDto): void {
    this.modifie = garant.id;
    this.accord = { ...garant.accord };
  }

  enregistrerAccord(garant: GarantDto): void {
    this.lancer(this.service.accordEcrit(garant.id, this.accord), (g) => {
      this.garants = this.garants!.map((x) => (x.id === g.id ? g : x));
      this.modifie = '';
    });
  }

  renvoyer(garant: GarantDto): void {
    this.lancer(this.service.renvoyerActivation(garant.id), () => Swal.fire({ icon: 'success', title: 'Nouveau lien demandé', text: `Il part à ${garant.email}.` }));
  }

  retirer(garant: GarantDto): void {
    confirmer(`Retirer ${garant.garant} ?`, 'Retirer', `Cette personne ne verra plus rien du dossier de ${garant.etudiant}.`).subscribe(() =>
      this.lancer(this.service.retirer(garant.id), () => (this.garants = this.garants!.filter((g) => g.id !== garant.id)))
    );
  }

  regler(): void {
    this.lancer(this.service.regler(this.majorite!), () => {
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
      this.service.garants().subscribe({ next: (g) => (this.garants = g), error: () => undefined });
    });
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}

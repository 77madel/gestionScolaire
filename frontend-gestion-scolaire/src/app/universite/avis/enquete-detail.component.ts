import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ETATS_ENQUETE, EnqueteDto, ResultatCoursDto, ResultatsDto, portee } from './avis.model';
import { AvisService } from './avis.service';
import { ResultatCoursComponent } from './resultat-cours.component';

/** Suivi d'une enquête, puis ses résultats une fois terminée. */
@Component({
  selector: 'app-enquete-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, ResultatCoursComponent],
  templateUrl: './enquete-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class EnqueteDetailComponent implements OnInit {
  resultats: ResultatsDto | null = null;
  ouvert = '';
  nouvelleFin = '';
  envoi = false;
  erreur = '';
  readonly etats = ETATS_ENQUETE;
  readonly portee = portee;
  readonly aujourdHui = aujourdHui();

  constructor(private service: AvisService, readonly scolarite: ScolariteService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.route.paramMap.subscribe((p) => this.charger(p.get('id')!));
  }

  charger(id: string): void {
    this.service.resultats(id).subscribe({
      next: (r) => {
        this.resultats = r;
        this.nouvelleFin = r.enquete.fin;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  cle(c: ResultatCoursDto): string {
    return `${c.ecCode} ${c.enseignantId}`;
  }

  total(champ: 'reponses' | 'attendues'): number {
    return this.resultats!.cours.reduce((t, c) => t + c[champ], 0);
  }

  finMin(e: EnqueteDto): string {
    return e.debut > this.aujourdHui ? e.debut : this.aujourdHui;
  }

  finMax(e: EnqueteDto): string {
    return decaler(e.debut, { mois: 3 });
  }

  changerFin(e: EnqueteDto): void {
    this.envoi = true;
    executer(this.service.changerFin(e.id, this.nouvelleFin).pipe(finalize(() => (this.envoi = false))), () => this.charger(e.id));
  }

  arreter(e: EnqueteDto): void {
    executer(
      confirmer("Terminer l'enquête maintenant ?", 'Terminer', 'Les étudiants ne pourront plus répondre et elle ne se rouvrira pas. Les résultats seront visibles.').pipe(switchMap(() => this.service.arreter(e.id))),
      () => this.charger(e.id)
    );
  }

  supprimer(e: EnqueteDto): void {
    executer(confirmer('Supprimer cette enquête ?', 'Supprimer').pipe(switchMap(() => this.service.supprimer(e.id))), () => this.router.navigate(['/universite/avis']));
  }

  retirer(commentaire: string): void {
    executer(
      confirmer('Retirer ce commentaire ?', 'Retirer', "Réservé aux insultes et aux propos déplacés. L'enseignant ne le verra plus.").pipe(switchMap(() => this.service.retirerCommentaire(commentaire))),
      () => this.charger(this.resultats!.enquete.id)
    );
  }
}

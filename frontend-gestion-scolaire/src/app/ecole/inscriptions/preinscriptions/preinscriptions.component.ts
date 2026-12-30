import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { switchMap } from 'rxjs';
import {
  AnneeScolaireService, AuthService, ClasseDto, ClasseService, PIECES, Page, PreinscriptionDto, PreinscriptionService, Role, StatutPreinscription, confirmer, demanderTexte, executer,
  montrerDocument, naissance,
} from '@core';
import { DoublonsComponent } from '../../partage/doublons.component';

/** Demandes déposées en ligne : le secrétariat vérifie, choisit la classe, puis le dossier part à la direction (INS-09). */
@Component({
  selector: 'app-preinscriptions',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, DoublonsComponent],
  templateUrl: './preinscriptions.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class PreinscriptionsComponent implements OnInit {
  readonly onglets: { cle: StatutPreinscription; libelle: string }[] = [
    { cle: 'DEPOSEE', libelle: 'À vérifier' }, { cle: 'ACCEPTEE', libelle: 'Acceptées' }, { cle: 'REFUSEE', libelle: 'Refusées' },
  ];
  statut: StatutPreinscription = 'DEPOSEE';
  page: Page<PreinscriptionDto> | null = null;
  numero = 0;
  classes: ClasseDto[] = [];
  classeDe: Record<string, string> = {};
  /** Élève déjà enregistré à qui rattacher la demande ; vide pour créer un nouveau dossier. */
  eleveDe: Record<string, string> = {};
  chargement = true;
  erreur = '';
  readonly pieces = PIECES;
  readonly naissance = naissance;
  readonly direction: boolean;

  constructor(private service: PreinscriptionService, private annees: AnneeScolaireService, private classesService: ClasseService, private router: Router, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 100 }))).subscribe({ next: (p) => (this.classes = p.content), error: () => undefined });
    this.charger();
  }

  voir(statut: StatutPreinscription): void {
    this.statut = statut;
    this.numero = 0;
    this.page = null;
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.service.lister(this.statut, this.numero).subscribe({
      next: (p) => {
        this.page = p;
        p.content.forEach((d) => {
          this.classeDe[d.id] ??= '';
          this.eleveDe[d.id] ??= '';
        });
        this.chargement = false;
      },
      error: (e: Error) => {
        this.erreur = e.message;
        this.chargement = false;
      },
    });
  }

  classesDe(d: PreinscriptionDto): ClasseDto[] {
    return this.classes.filter((c) => c.niveauId === d.niveauId);
  }

  voirPiece(id: string, nom: string): void {
    executer(this.service.piece(id), (b) => montrerDocument(b, nom));
  }

  accepter(d: PreinscriptionDto): void {
    executer(
      confirmer(`Accepter la demande de ${d.prenom} ${d.nom} ?`, 'Accepter', "Le dossier est créé avec ses pièces, puis part à la validation de la direction.").pipe(
        switchMap(() => this.service.accepter(d.id, this.classeDe[d.id], this.eleveDe[d.id] || null))
      ),
      (r) => this.router.navigate(['/ecole/inscriptions/fiche', r.inscriptionId])
    );
  }

  refuser(d: PreinscriptionDto): void {
    executer(demanderTexte('Pourquoi refuser cette demande ? La famille lira ce motif.', 'Refuser', 255).pipe(switchMap((m) => this.service.refuser(d.id, m))), () => this.charger());
  }
}

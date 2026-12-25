import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import {
  InscriptionDto,
  LIBELLES_MODE_VERSEMENT,
  LIBELLES_TYPE_INSCRIPTION,
  ModeVersement,
  STATUTS_INSCRIPTION,
  UeSuivieDto,
  VersementDto,
  VersementSaisieDto,
} from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Fiche d'inscription : frais, validation, UE suivies et groupes. */
@Component({
  selector: 'app-inscription-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './inscription-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class InscriptionDetailComponent implements OnInit {
  inscription: InscriptionDto | null = null;
  erreur = '';
  versement: VersementSaisieDto | null = null;
  derogation: { motif: string; echeance: string } | null = null;
  readonly statuts = STATUTS_INSCRIPTION;
  readonly types = LIBELLES_TYPE_INSCRIPTION;
  readonly modes = LIBELLES_MODE_VERSEMENT;
  readonly codesMode = Object.keys(LIBELLES_MODE_VERSEMENT) as ModeVersement[];

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.scolarite.inscription(this.route.snapshot.paramMap.get('id') as string).subscribe({
      next: (i) => (this.inscription = i),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get modifiable(): boolean {
    return this.scolarite.peutGerer && this.inscription?.statut !== 'ANNULEE';
  }

  get reste(): number {
    return this.inscription ? this.inscription.montant - this.inscription.verse : 0;
  }

  get derogationValable(): boolean {
    const jour = new Date();
    const aujourdHui = `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`;
    return (this.inscription?.derogationEcheance ?? '') >= aujourdHui;
  }

  get peutValider(): boolean {
    const i = this.inscription;
    return !!i && (i.verse >= i.minimum || this.derogationValable);
  }

  ouvrirVersement(): void {
    this.derogation = null;
    this.versement = { montant: this.reste, mode: 'ESPECES', reference: null };
  }

  enregistrerVersement(i: InscriptionDto): void {
    if (this.versement) this.executer(this.scolarite.verser(i.id, this.versement));
  }

  annulerVersement(i: InscriptionDto, v: VersementDto): void {
    this.executer(
      demanderTexte(`Pourquoi annuler le versement ${v.numero} ?`, 'Annuler le versement', 500).pipe(
        switchMap((motif) => this.scolarite.annulerVersement(i.id, v.id, motif))
      )
    );
  }

  ouvrirDerogation(): void {
    this.versement = null;
    this.derogation = { motif: '', echeance: '' };
  }

  enregistrerDerogation(i: InscriptionDto): void {
    if (this.derogation) this.executer(this.scolarite.accorderDerogation(i.id, this.derogation.motif, this.derogation.echeance));
  }

  valider(i: InscriptionDto): void {
    this.executer(confirmer(`Valider l'inscription de ${i.prenom} ${i.nom} ?`, 'Valider').pipe(switchMap(() => this.scolarite.validerInscription(i.id))));
  }

  annuler(i: InscriptionDto): void {
    this.executer(
      demanderTexte("Pourquoi annuler cette inscription ?", "Annuler l'inscription", 500).pipe(
        switchMap((motif) => this.scolarite.annulerInscription(i.id, motif))
      )
    );
  }

  /** Une seule UE par groupe d'options : choisir l'une retire l'autre. */
  choisirOption(i: InscriptionDto, semestre: number, ue: UeSuivieDto): void {
    const options = i.semestres.flatMap((s) =>
      s.ues.filter((u) => !u.obligatoire && u.suivie && !(s.numero === semestre && u.groupeOption?.toLowerCase() === ue.groupeOption?.toLowerCase()))
    );
    this.executer(this.scolarite.choisirOptions(i.id, [...options, ue].map((u) => u.ueId)));
  }

  private executer(action: Observable<InscriptionDto>): void {
    executer(action, (i) => {
      this.inscription = i;
      this.versement = null;
      this.derogation = null;
    });
  }
}

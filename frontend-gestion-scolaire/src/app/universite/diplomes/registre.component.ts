import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { aujourdHui } from '../bornes-dates';
import { demanderTexte, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { telecharger } from '../telechargement';
import { DocumentDto, ETATS_DOCUMENT, TYPES_DOCUMENT, TypeDocument } from './diplomes.model';
import { DiplomesService } from './diplomes.service';

/** Registre des documents délivrés : remise, duplicata, annulation et réimpression (EF-DIP-05, 07 et 09). */
@Component({
  selector: 'app-registre',
  imports: [DatePipe, FormsModule, FeatherModule],
  templateUrl: './registre.component.html',
  styleUrls: ['../universite.scss'],
})
export class RegistreComponent implements OnInit {
  readonly jour = aujourdHui();
  type: TypeDocument = 'DIPLOME';
  annee = Number(this.jour.slice(0, 4));
  annees = [this.annee];
  documents: DocumentDto[] | null = null;
  recherche = '';
  coches = new Set<string>();
  remise: { document: DocumentDto; le: string; a: string } | null = null;
  chargement = false;
  erreur = '';
  readonly types = TYPES_DOCUMENT;
  readonly listeTypes = Object.keys(TYPES_DOCUMENT) as TypeDocument[];
  readonly etats = ETATS_DOCUMENT;

  constructor(private service: DiplomesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.remise = null;
    this.coches.clear();
    this.service.registre(this.type, this.annee).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (r) => {
        this.documents = r.documents;
        this.annees = [...new Set([this.annee, Number(this.jour.slice(0, 4)), ...r.annees])].sort((a, b) => b - a);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get affiches(): DocumentDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.documents ?? []).filter((d) => `${d.nom} ${d.prenom} ${d.nom} ${d.matricule} ${d.numero}`.toLowerCase().includes(mot));
  }

  get choisis(): DocumentDto[] {
    return this.affiches.filter((d) => this.coches.has(d.id));
  }

  cocher(d: DocumentDto): void {
    if (!this.coches.delete(d.id)) this.coches.add(d.id);
  }

  /** Après une panne d'imprimante, le lot reprend à ce document. */
  cocherDepuis(d: DocumentDto): void {
    this.coches = new Set(this.affiches.filter((x) => x.etat === 'VALIDE' && x.numero >= d.numero).map((x) => x.id));
  }

  imprimer(documents: DocumentDto[]): void {
    telecharger(this.service.imprimer(documents.map((d) => d.id)), documents.length === 1 ? `${documents[0].numero}.pdf` : `${this.type.toLowerCase()}s-${this.annee}.pdf`);
  }

  exporter(): void {
    telecharger(this.service.classeur(this.type, this.annee), `registre-${this.type.toLowerCase()}s-${this.annee}.xlsx`);
  }

  ouvrirRemise(d: DocumentDto): void {
    this.remise = { document: d, le: d.remisLe ?? this.jour, a: d.remisA ?? `${d.prenom} ${d.nom}` };
  }

  remettre(): void {
    const r = this.remise;
    if (r) executer(this.service.remettre(r.document.id, r.le, r.a), () => this.charger());
  }

  dupliquer(d: DocumentDto): void {
    demanderTexte(`Pourquoi un duplicata de ${d.numero} ?`, 'Créer le duplicata', 500, 'Perte, vol, document abîmé…')
      .pipe(switchMap((motif) => this.service.dupliquer(d.id, motif)))
      .subscribe({
        next: (nouveau) => {
          this.charger();
          Swal.fire({ icon: 'success', title: 'Duplicata créé', text: `Il porte le numéro ${nouveau.numero}. L'ancien document n'est plus valable.` });
        },
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
      });
  }

  annuler(d: DocumentDto): void {
    demanderTexte(`Pourquoi annuler ${d.numero} ?`, 'Annuler ce document', 500, 'Il apparaîtra annulé à la vérification')
      .subscribe((motif) => executer(this.service.annuler(d.id, motif), () => this.charger()));
  }
}

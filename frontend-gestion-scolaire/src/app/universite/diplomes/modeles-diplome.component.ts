import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import Swal from 'sweetalert2';
import { confirmer, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { telecharger } from '../telechargement';
import { ModeleDto, ParametresDto, TYPES_DOCUMENT } from './diplomes.model';
import { DiplomesService } from './diplomes.service';
import { MaquetteComponent } from './maquette.component';
import { placerSignatures } from './maquette.model';
import { SignatureComponent } from './signature.component';

/** Conditions, mentions et textes des documents : chaque université met les siens (EF-DIP-02). */
@Component({
  selector: 'app-modeles-diplome',
  imports: [DatePipe, FormsModule, FeatherModule, MaquetteComponent, SignatureComponent],
  templateUrl: './modeles-diplome.component.html',
  styleUrls: ['../universite.scss'],
})
export class ModelesDiplomeComponent implements OnInit {
  parametres: ParametresDto | null = null;
  modele: ModeleDto | null = null;
  motsMaquette: string[] = [];
  /** Images des deux signatures du modèle affiché. */
  signatures = ['', ''];
  service = '';
  erreur = '';
  readonly types = TYPES_DOCUMENT;

  constructor(private api: DiplomesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.api.parametres().subscribe({ next: (p) => this.afficher(p, 0), error: (e: Error) => (this.erreur = e.message) });
  }

  private afficher(p: ParametresDto, rang: number): void {
    this.parametres = p;
    this.motsMaquette = [...p.mots, ...p.motsMaquette];
    this.modele = p.modeles[rang];
  }

  private get rang(): number {
    return this.parametres?.modeles.findIndex((m) => m.type === this.modele?.type) ?? 0;
  }

  // --- Règles ---

  ajouterService(): void {
    const nom = this.service.trim();
    if (nom && this.parametres) this.parametres.reglage.quitus.push(nom);
    this.service = '';
  }

  enregistrerRegles(): void {
    const p = this.parametres;
    if (!p) return;
    this.ajouterService();
    executer(this.api.regler(p.reglage), (r) => {
      // Un texte en cours de modification n'est pas perdu.
      p.reglage = r.reglage;
      this.succes('Règles enregistrées');
    });
  }

  // --- Modèles ---

  inserer(champ: HTMLTextAreaElement, mot: string): void {
    if (!this.modele) return;
    const debut = champ.selectionStart ?? this.modele.corps.length;
    this.modele.corps = `${this.modele.corps.slice(0, debut)}{${mot}}${this.modele.corps.slice(champ.selectionEnd ?? debut)}`;
    champ.focus();
  }

  signer(modele: ModeleDto, rang: 1 | 2, id: string | null): void {
    if (rang === 1) modele.signatureId = id;
    else modele.secondeSignatureId = id;
    if (modele.maquette) placerSignatures(modele.maquette, [modele.signatureId, modele.secondeSignatureId]);
  }

  montrer(rang: 1 | 2, image: string): void {
    this.signatures = rang === 1 ? [image, this.signatures[1]] : [this.signatures[0], image];
  }

  retirerMaquette(modele: ModeleDto): void {
    confirmer('Revenir à la mise en page de DoniSo ?', 'Revenir', 'Les places réglées sur cette maquette seront perdues. Les documents déjà édités ne changent pas.')
      .subscribe(() => (modele.maquette = null));
  }

  apercu(): void {
    if (this.modele) telecharger(this.api.apercu(this.modele), 'apercu.pdf');
  }

  valider(): void {
    if (!this.modele) return;
    const rang = this.rang;
    executer(this.api.validerModele(this.modele), (r) => {
      if (!this.parametres) return;
      this.parametres.modeles[rang] = r.modeles[rang];
      this.modele = r.modeles[rang];
      this.succes('Modèle validé');
    });
  }

  private succes(title: string): void {
    Swal.fire({ icon: 'success', title, timer: 1500, showConfirmButton: false });
  }
}

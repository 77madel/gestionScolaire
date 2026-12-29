import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { CasPiece, FORMULAIRE, InscriptionService, PIECES, ReglageInscriptionDto, TypePieceJustificative } from '@core';

/** Ce que l'école choisit pour ses inscriptions : pièces, rappels, accueil provisoire et préinscription en ligne. */
@Component({
  selector: 'app-reglages-inscription',
  imports: [FORMULAIRE, RouterLink, FeatherModule],
  templateUrl: './reglages-inscription.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class ReglagesInscriptionComponent implements OnInit {
  reglages: ReglageInscriptionDto | null = null;
  /** Cas choisi pour chaque pièce ; vide si elle n'est pas demandée. */
  cas: Partial<Record<TypePieceJustificative, CasPiece | ''>> = {};
  enCours = false;
  erreur = '';
  readonly pieces = [
    TypePieceJustificative.EXTRAIT_NAISSANCE, TypePieceJustificative.BULLETIN_ANTERIEUR, TypePieceJustificative.CERTIFICAT_SCOLARITE,
    TypePieceJustificative.CERTIFICAT_TRANSFERT, TypePieceJustificative.ATTESTATION_DEF,
  ];
  readonly libelles = PIECES;
  readonly choix: { cle: CasPiece | ''; libelle: string }[] = [
    { cle: '', libelle: 'Non demandée' },
    { cle: 'TOUS', libelle: 'À tous les élèves' },
    { cle: 'NOUVEAUX', libelle: 'Aux nouveaux' },
    { cle: 'TRANSFERES', libelle: "À ceux qui viennent d'une autre école" },
    { cle: 'ENTREE_LYCEE', libelle: "À l'entrée au lycée" },
  ];

  constructor(private service: InscriptionService) {}

  ngOnInit(): void {
    this.service.reglages().subscribe({ next: (r) => this.afficher(r), error: (e: Error) => (this.erreur = e.message) });
  }

  get lien(): string {
    return `${location.origin}${location.pathname}#/preinscription/${this.reglages?.adresse}`;
  }

  copier(): void {
    navigator.clipboard.writeText(this.lien).then(() => Swal.fire({ icon: 'success', title: 'Adresse copiée', timer: 1200, showConfirmButton: false }));
  }

  enregistrer(): void {
    if (!this.reglages) return;
    this.enCours = true;
    this.erreur = '';
    const pieces = this.pieces.filter((p) => this.cas[p]).map((type) => ({ type, cas: this.cas[type] as CasPiece }));
    this.service
      .enregistrerReglages({ ...this.reglages, pieces })
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({
        next: (r) => {
          this.afficher(r);
          Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  private afficher(r: ReglageInscriptionDto): void {
    this.reglages = r;
    this.pieces.forEach((p) => (this.cas[p] = r.pieces.find((x) => x.type === p)?.cas ?? ''));
  }
}

import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { aujourdHui } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { TypeGroupe } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { PIECES, RegleServiceDto, ReglageVacationDto, STATUTS_ENSEIGNANT, TauxDto, TypePiece } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Règles de service, pièces demandées et prix des heures : chaque université fixe les siens. */
@Component({
  selector: 'app-reglage-vacations',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink],
  templateUrl: './reglage-vacations.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageVacationsComponent implements OnInit {
  reglage: ReglageVacationDto | null = null;
  taux: TauxDto[] = [];
  nouveau: TauxDto = ReglageVacationsComponent.vide();
  envoi = false;
  erreur = '';
  readonly statuts = STATUTS_ENSEIGNANT;
  readonly pieces = PIECES;
  readonly codesPiece = Object.keys(PIECES) as TypePiece[];
  readonly types: TypeGroupe[] = ['CM', 'TD', 'TP'];

  constructor(private service: VacationsService, readonly scolarite: ScolariteService) {}

  private static vide(): TauxDto {
    return { id: null, grade: null, type: null, montant: null as unknown as number, depuis: aujourdHui() };
  }

  ngOnInit(): void {
    const error = (e: Error) => (this.erreur = e.message);
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error });
    this.service.taux().subscribe({ next: (t) => (this.taux = t), error });
  }

  basculer(regle: RegleServiceDto, piece: TypePiece): void {
    regle.pieces = regle.pieces.includes(piece) ? regle.pieces.filter((p) => p !== piece) : [...regle.pieces, piece];
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.regler(this.reglage!).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  ajouter(): void {
    this.envoi = true;
    executer(this.service.ajouterTaux({ ...this.nouveau, grade: this.nouveau.grade?.trim() || null }).pipe(finalize(() => (this.envoi = false))), (t) => {
      this.taux = t;
      this.nouveau = ReglageVacationsComponent.vide();
    });
  }

  retirer(t: TauxDto): void {
    executer(
      confirmer('Retirer ce prix ?', 'Retirer', 'Les états déjà établis gardent leur montant.').pipe(switchMap(() => this.service.retirerTaux(t.id!))),
      (reste) => (this.taux = reste)
    );
  }
}

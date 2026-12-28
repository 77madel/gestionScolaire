import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { CoursAEvaluerDto, MonEnqueteDto, REPONSES } from './avis.model';
import { AvisService } from './avis.service';

/** L'étudiant donne son avis sur ses cours, sans que son nom soit gardé avec ses réponses. */
@Component({
  selector: 'app-mes-avis',
  imports: [DatePipe, FormsModule],
  templateUrl: './mes-avis.component.html',
  styleUrls: ['../universite.scss'],
})
export class MesAvisComponent implements OnInit {
  enquetes: MonEnqueteDto[] | null = null;
  enquete: MonEnqueteDto | null = null;
  cours: CoursAEvaluerDto | null = null;
  notes: (number | null)[] = [];
  commentaire = '';
  envoi = false;
  erreur = '';
  readonly reponses = REPONSES;

  constructor(private service: AvisService) {}

  get complet(): boolean {
    return this.notes.every((n) => n !== null);
  }

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.cours = null;
    this.service.aRemplir().subscribe({ next: (e) => (this.enquetes = e), error: (e: Error) => (this.erreur = e.message) });
  }

  choisir(enquete: MonEnqueteDto, cours: CoursAEvaluerDto): void {
    this.enquete = enquete;
    this.cours = cours;
    this.notes = enquete.questions.map(() => null);
    this.commentaire = '';
    window.scrollTo(0, 0);
  }

  envoyer(): void {
    this.envoi = true;
    const avis = { ecCode: this.cours!.ecCode, enseignant: this.cours!.enseignantId, notes: this.notes as number[], commentaire: this.commentaire.trim() || null };
    executer(this.service.repondre(this.enquete!.id, avis).pipe(finalize(() => (this.envoi = false))), () => {
      Swal.fire({ icon: 'success', title: 'Merci pour ton avis', timer: 1500, showConfirmButton: false });
      this.charger();
    });
  }
}

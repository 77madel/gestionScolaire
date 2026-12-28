import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { executer } from '../confirmation';
import { PARTIES_SYLLABUS, SyllabusDto, SyllabusSaisie } from './programmes.model';
import { ProgrammesService } from './programmes.service';

/** Programme détaillé d'un EC, à lire, à écrire et à imprimer (EF-MAQ-09). */
@Component({
  selector: 'app-syllabus',
  imports: [DatePipe, FormsModule, FeatherModule],
  templateUrl: './syllabus.component.html',
  styleUrls: ['../universite.scss'],
})
export class SyllabusComponent implements OnInit {
  @Input({ required: true }) ecId!: string;
  @Output() enregistre = new EventEmitter<SyllabusDto>();
  programme: SyllabusDto | null = null;
  saisie: SyllabusSaisie | null = null;
  envoi = false;
  erreur = '';
  readonly parties = PARTIES_SYLLABUS;

  constructor(readonly service: ProgrammesService) {}

  ngOnInit(): void {
    this.service.programme(this.ecId).subscribe({ next: (p) => (this.programme = p), error: (e: Error) => (this.erreur = e.message) });
  }

  modifier(p: SyllabusDto): void {
    this.saisie = { objectifs: p.objectifs, plan: p.plan, evaluation: p.evaluation, bibliographie: p.bibliographie };
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.enregistrer(this.ecId, this.saisie!).pipe(finalize(() => (this.envoi = false))), (p) => {
      this.programme = p;
      this.saisie = null;
      this.enregistre.emit(p);
    });
  }
}

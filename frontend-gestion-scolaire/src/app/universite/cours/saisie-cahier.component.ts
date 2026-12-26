import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { executer } from '../confirmation';
import { CahierDto, EspaceCoursDto, SeanceCoursDto, nomSeance } from './cours.model';
import { CoursService } from './cours.service';

/** Contenu traité et travail demandé, pour une séance ou pour un jour sans séance (EF-CRS-04). */
@Component({
  selector: 'app-saisie-cahier',
  imports: [FormsModule],
  templateUrl: './saisie-cahier.component.html',
  styleUrls: ['../universite.scss'],
})
export class SaisieCahierComponent implements OnInit {
  @Input({ required: true }) espace!: EspaceCoursDto;
  @Input() page: CahierDto | null = null;
  @Output() enregistre = new EventEmitter<EspaceCoursDto>();
  @Output() ferme = new EventEmitter<void>();

  seances: SeanceCoursDto[] = [];
  seanceId = '';
  groupeId = '';
  jour = '';
  contenu = '';
  travail = '';
  travailPour = '';
  envoi = false;
  readonly nom = nomSeance;

  constructor(private service: CoursService) {}

  ngOnInit(): void {
    const p = this.page;
    // La dernière séance d'abord : c'est elle qu'on remplit en sortant du cours.
    this.seances = this.espace.seances.filter((s) => s.commencee && (!s.remplie || s.id === p?.seanceId)).reverse();
    this.seanceId = p ? p.seanceId ?? '' : this.seances[0]?.id ?? '';
    this.groupeId = p?.groupeId ?? '';
    this.jour = p && !p.seanceId ? p.jour : '';
    this.contenu = p?.contenu ?? '';
    this.travail = p?.travail ?? '';
    this.travailPour = p?.travailPour ?? '';
  }

  /** La séance enregistrée a été reportée, ou vient d'un collègue : elle reste proposée. */
  get seanceAbsente(): boolean {
    return !!this.page?.seanceId && !this.seances.some((s) => s.id === this.page!.seanceId);
  }

  get groupeAbsent(): boolean {
    return !!this.page?.groupeId && !this.espace.groupes.some((g) => g.id === this.page!.groupeId);
  }

  get debut(): string {
    return this.seanceId ? this.seances.find((s) => s.id === this.seanceId)?.debut.slice(0, 10) ?? this.page?.jour ?? '' : this.jour;
  }

  enregistrer(): void {
    this.envoi = true;
    const travail = this.travail.trim() || null;
    const saisie = {
      seanceId: this.seanceId || null, groupeId: this.seanceId ? null : this.groupeId || null, jour: this.seanceId ? null : this.jour,
      contenu: this.contenu.trim(), travail, travailPour: travail ? this.travailPour : null,
    };
    executer(this.service.enregistrerCahier(this.espace.cours, this.page?.id ?? null, saisie).pipe(finalize(() => (this.envoi = false))), (e) => this.enregistre.emit(e));
  }
}

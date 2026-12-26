import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { executer } from '../confirmation';
import { ChoixCibleComponent } from './choix-cible.component';
import { EspaceCoursDto, FORMATS_ACCEPTES, SupportDto, cibleDe, depuisCible } from './cours.model';
import { CoursService } from './cours.service';

/** Ajoute un document ou un lien au cours, ou le corrige. */
@Component({
  selector: 'app-saisie-support',
  imports: [FormsModule, ChoixCibleComponent],
  templateUrl: './saisie-support.component.html',
  styleUrls: ['../universite.scss'],
})
export class SaisieSupportComponent implements OnInit {
  @Input({ required: true }) espace!: EspaceCoursDto;
  @Input() support: SupportDto | null = null;
  @Output() enregistre = new EventEmitter<EspaceCoursDto>();
  @Output() ferme = new EventEmitter<void>();

  titre = '';
  description = '';
  lien = '';
  cible = '';
  programme = false;
  publieLe = '';
  fichier: File | null = null;
  envoi = false;
  readonly formats = FORMATS_ACCEPTES;

  constructor(private service: CoursService) {}

  ngOnInit(): void {
    const s = this.support;
    if (!s) return;
    this.titre = s.titre;
    this.description = s.description ?? '';
    this.lien = s.lien ?? '';
    this.cible = cibleDe(s);
    this.programme = !s.publie;
    this.publieLe = s.publie ? '' : s.publieLe.slice(0, 16);
  }

  /** Le nom du fichier fait un bon titre de départ. */
  choisir(champ: HTMLInputElement): void {
    this.fichier = champ.files?.[0] ?? null;
    if (this.fichier && !this.titre.trim()) this.titre = this.fichier.name.replace(/\.[^.]+$/, '').slice(0, 150);
  }

  get complet(): boolean {
    return !!(this.fichier || this.lien.trim() || this.support?.nomFichier);
  }

  enregistrer(): void {
    this.envoi = true;
    const champs = { titre: this.titre.trim(), description: this.description.trim(), lien: this.lien.trim(), publieLe: this.programme ? this.publieLe : null, ...depuisCible(this.cible) };
    executer(this.service.enregistrerSupport(this.espace.cours, this.support?.id ?? null, champs, this.fichier).pipe(finalize(() => (this.envoi = false))), (e) => this.enregistre.emit(e));
  }
}

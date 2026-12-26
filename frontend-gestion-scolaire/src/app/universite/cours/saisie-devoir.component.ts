import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ChoixCibleComponent } from './choix-cible.component';
import { Champs, DevoirDto, FORMATS_ACCEPTES, GroupeCoursDto, cibleDe, depuisCible } from './cours.model';

/** Champs d'un devoir ; c'est la page qui l'enregistre. */
@Component({
  selector: 'app-saisie-devoir',
  imports: [FormsModule, ChoixCibleComponent],
  templateUrl: './saisie-devoir.component.html',
  styleUrls: ['../universite.scss'],
})
export class SaisieDevoirComponent implements OnInit {
  @Input() devoir: DevoirDto | null = null;
  @Input() groupes: GroupeCoursDto[] = [];
  @Input({ required: true }) tailleMo!: number;
  @Input() envoi = false;
  @Output() valide = new EventEmitter<{ champs: Champs; fichier: File | null }>();
  @Output() ferme = new EventEmitter<void>();

  titre = '';
  consigne = '';
  cible = '';
  limite = '';
  retardAccepte = false;
  programme = false;
  publieLe = '';
  fichier: File | null = null;
  readonly formats = FORMATS_ACCEPTES;

  ngOnInit(): void {
    const d = this.devoir;
    if (!d) return;
    this.titre = d.titre;
    this.consigne = d.consigne ?? '';
    this.cible = cibleDe(d);
    this.limite = d.limite.slice(0, 16);
    this.retardAccepte = d.retardAccepte;
    this.programme = !d.publie;
    this.publieLe = d.publie ? '' : d.publieLe.slice(0, 16);
  }

  get complet(): boolean {
    return !!(this.consigne.trim() || this.fichier || this.devoir?.nomFichier);
  }

  enregistrer(): void {
    this.valide.emit({
      champs: {
        titre: this.titre.trim(), consigne: this.consigne.trim(), limite: this.limite, retardAccepte: this.retardAccepte, publieLe: this.programme ? this.publieLe : null,
        groupeId: depuisCible(this.cible).groupeId,
      },
      fichier: this.fichier,
    });
  }
}

import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { ImportClasseurComponent } from '../import-classeur.component';
import { CandidatureResumeDto, CibleImport, STATUTS_CANDIDATURE, StatutCandidature } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Candidatures d'une campagne, classées selon les critères de la campagne (EF-ADM-06). */
@Component({
  selector: 'app-candidatures',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ImportClasseurComponent],
  templateUrl: './candidatures.component.html',
  styleUrls: ['../universite.scss'],
})
export class CandidaturesComponent implements OnInit {
  campagneId = '';
  candidatures: CandidatureResumeDto[] = [];
  statut: StatutCandidature | '' = '';
  recherche = '';
  chargement = true;
  importOuvert = false;
  /** Gardée telle quelle : un nouvel objet à chaque affichage relancerait le composant d'import. */
  cibleImport: CibleImport = { type: 'candidats', campagne: '' };
  erreur = '';
  readonly statuts = STATUTS_CANDIDATURE;
  readonly codes = Object.keys(STATUTS_CANDIDATURE) as StatutCandidature[];

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.campagneId = this.route.snapshot.paramMap.get('campagneId') as string;
    this.cibleImport = { type: 'candidats', campagne: this.campagneId };
    this.charger();
  }

  charger(): void {
    this.scolarite
      .candidatures(this.campagneId)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (c) => (this.candidatures = c), error: (e: Error) => (this.erreur = e.message) });
  }

  get lignes(): CandidatureResumeDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return this.candidatures.filter(
      (c) => (!this.statut || c.statut === this.statut) && `${c.nom} ${c.prenom} ${c.nom} ${c.numero} ${c.telephone ?? ''}`.toLowerCase().includes(mot)
    );
  }
}

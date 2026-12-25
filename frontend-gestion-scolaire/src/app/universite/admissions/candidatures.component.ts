import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { CandidatureResumeDto, STATUTS_CANDIDATURE, StatutCandidature } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Candidatures d'une campagne, classées par moyenne du diplôme d'accès. */
@Component({
  selector: 'app-candidatures',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './candidatures.component.html',
  styleUrls: ['../universite.scss'],
})
export class CandidaturesComponent implements OnInit {
  campagneId = '';
  candidatures: CandidatureResumeDto[] = [];
  statut: StatutCandidature | '' = '';
  recherche = '';
  chargement = true;
  erreur = '';
  readonly statuts = STATUTS_CANDIDATURE;
  readonly codes = Object.keys(STATUTS_CANDIDATURE) as StatutCandidature[];

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.campagneId = this.route.snapshot.paramMap.get('campagneId') as string;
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

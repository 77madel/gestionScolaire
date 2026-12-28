import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { MentionDonneesComponent } from '../confidentialite/mention-donnees.component';
import { LIBELLES_LIEN_GARANT, LienGarant } from '../scolarite.model';
import { telecharger } from '../telechargement';
import { AccesEtudiant, CoordonneesDto, DossierReinscriptionDto, ReinscriptionEnLigneService } from './reinscription-en-ligne.service';

/** Page publique : l'étudiant connu met à jour ses coordonnées et confirme sa réinscription (EF-INS-05). */
@Component({
  selector: 'app-reinscription-en-ligne',
  imports: [DatePipe, DecimalPipe, FormsModule, FeatherModule, MentionDonneesComponent],
  templateUrl: './reinscription-en-ligne.component.html',
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class ReinscriptionEnLigneComponent implements OnInit {
  acces: AccesEtudiant = { matricule: '', code: '' };
  dossier: DossierReinscriptionDto | null = null;
  coordonnees: CoordonneesDto | null = null;
  enCours = false;
  erreur = '';
  readonly liens = LIBELLES_LIEN_GARANT;
  readonly codesLien = Object.keys(LIBELLES_LIEN_GARANT) as LienGarant[];
  universite = '';

  constructor(private service: ReinscriptionEnLigneService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.universite = this.route.snapshot.paramMap.get('universite') as string;
  }

  ouvrir(): void {
    this.executer(this.service.dossier(this.universite, this.acces));
  }

  confirmer(): void {
    if (!this.coordonnees) return;
    // Un champ effacé s'envoie comme une valeur absente.
    const saisie = Object.fromEntries(Object.entries(this.coordonnees).map(([cle, valeur]) => [cle, valeur || null])) as unknown as CoordonneesDto;
    this.executer(this.service.confirmer(this.universite, this.acces, saisie));
  }

  telechargerCertificat(d: DossierReinscriptionDto): void {
    telecharger(this.service.certificat(this.universite, this.acces), `certificat-${d.matricule}.pdf`);
  }

  /** Rien n'est gardé dans le navigateur : l'ordinateur est souvent partagé. */
  quitter(): void {
    this.acces = { matricule: '', code: '' };
    this.dossier = null;
    this.coordonnees = null;
    this.erreur = '';
  }

  private executer(action: Observable<DossierReinscriptionDto>): void {
    this.enCours = true;
    this.erreur = '';
    action.pipe(finalize(() => (this.enCours = false))).subscribe({
      next: (d) => {
        this.dossier = d;
        this.coordonnees = { ...d.coordonnees };
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}

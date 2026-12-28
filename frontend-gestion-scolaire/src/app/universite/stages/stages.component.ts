import { DatePipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { EntrepriseDto, EntrepriseSaisie, PartieConvention, SIGNATURES, StageDto, StageSaisie, StagesDto, etatStage } from './stages.model';
import { StagesService } from './stages.service';
import { SiDroitDirective } from '../droits/si-droit.directive';

/** Entreprises d'accueil et conventions de stage (EF-STG-01). */
@Component({
  selector: 'app-stages',
  imports: [SiDroitDirective, DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './stages.component.html',
  styleUrls: ['../universite.scss'],
})
export class StagesComponent {
  annee: AnneeDto | null = null;
  donnees: StagesDto | null = null;
  onglet: 'STAGES' | 'ENTREPRISES' = 'STAGES';
  recherche = '';
  ouvert: string | null = null;
  stageId: string | null = null;
  stage: StageSaisie | null = null;
  entrepriseId: string | null = null;
  entreprise: EntrepriseSaisie | null = null;
  jour = new Date().toLocaleDateString('en-CA');
  readonly aujourdhui = this.jour;
  envoi = false;
  erreur = '';
  readonly signatures = SIGNATURES;
  readonly etat = etatStage;

  constructor(readonly service: StagesService) {}

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.stage = null;
    this.erreur = '';
    this.service.lister(annee.id).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  get stages(): StageDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.donnees?.stages ?? []).filter((s) => `${s.numero} ${s.etudiant} ${s.matricule} ${s.entreprise}`.toLowerCase().includes(mot));
  }

  get entreprises(): EntrepriseDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.donnees?.entreprises ?? []).filter((e) => `${e.nom} ${e.secteur ?? ''}`.toLowerCase().includes(mot));
  }

  /** Une entreprise archivée reste visible sur le stage qu'elle accueille déjà. */
  get accueil(): EntrepriseDto[] {
    return (this.donnees?.entreprises ?? []).filter((e) => !e.archivee || e.id === this.stage?.entrepriseId);
  }

  estModifiable(s: StageDto): boolean {
    return !s.annuleLe && !s.signeEtudiant && !s.signeEntreprise && !s.signeUniversite;
  }

  // --- Stages ---

  saisir(s: StageDto | null): void {
    this.stageId = s?.id ?? null;
    this.stage = {
      anneeId: this.annee!.id, matricule: s?.matricule ?? '', entrepriseId: s?.entrepriseId ?? null, encadreurId: s?.encadreurId ?? null, sujet: s?.sujet ?? '',
      debut: s?.debut ?? '', fin: s?.fin ?? '', maitre: s?.maitre ?? '', maitreTelephone: s?.maitreTelephone ?? null,
    };
  }

  enregistrer(): void {
    if (this.stage) {
      this.agir(this.service.enregistrer(this.stageId, this.stage), (s) => {
        this.stage = null;
        this.ouvert = s.id;
      });
    }
  }

  signer(s: StageDto, partie: PartieConvention, date: string | null): void {
    this.agir(this.service.signer(s.id, partie, date));
  }

  joindre(s: StageDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    if (fichier) this.agir(this.service.joindre(s.id, fichier));
    champ.value = '';
  }

  annuler(s: StageDto): void {
    this.agir(demanderTexte(`Annuler le stage de ${s.etudiant} ?`, 'Annuler le stage', 500, 'Motif').pipe(switchMap((motif) => this.service.annuler(s.id, motif))));
  }

  // --- Entreprises ---

  saisirEntreprise(e: EntrepriseDto | null): void {
    this.entrepriseId = e?.id ?? null;
    this.entreprise = { nom: e?.nom ?? '', secteur: e?.secteur ?? null, adresse: e?.adresse ?? '', representant: e?.representant ?? '', telephone: e?.telephone ?? null, email: e?.email || null };
  }

  enregistrerEntreprise(): void {
    if (this.entreprise) this.agir(this.service.enregistrerEntreprise(this.entrepriseId, { ...this.entreprise, email: this.entreprise.email || null }), () => (this.entreprise = null));
  }

  archiver(e: EntrepriseDto): void {
    this.agir(confirmer(e.archivee ? `Réactiver ${e.nom} ?` : `Archiver ${e.nom} ?`, e.archivee ? 'Réactiver' : 'Archiver', e.archivee ? '' : 'Elle ne recevra plus de stagiaires. Ses stages restent.')
      .pipe(switchMap(() => this.service.archiverEntreprise(e.id, !e.archivee))));
  }

  private agir<T>(action: Observable<T>, ensuite: (resultat: T) => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (resultat) => {
      ensuite(resultat);
      this.service.lister(this.annee!.id).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
    });
  }
}

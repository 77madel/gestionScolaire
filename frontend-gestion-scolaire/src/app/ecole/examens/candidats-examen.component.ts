import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges, OnInit, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable } from 'rxjs';
import {
  CandidatDto, CandidatsDto, ExamensEcoleService, FORMULAIRE, FiliereDto, FiliereService, RESULTATS_EXAMEN, ResultatExamen, STATUTS_DOSSIER_EXAMEN, StatutDossierExamen, aujourdhui, confirmer, executer,
} from '@core';
import Swal from 'sweetalert2';

type Vue = StatutDossierExamen | '';

/** Dossiers d'un examen national : ce qui manque, l'envoi au centre, puis les résultats officiels. */
@Component({
  selector: 'app-candidats-examen',
  imports: [DatePipe, FORMULAIRE, FeatherModule, RouterLink],
  templateUrl: './candidats-examen.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class CandidatsExamenComponent implements OnInit, OnChanges {
  @Input({ required: true }) donnees!: CandidatsDto;
  readonly ecrit = output<void>();
  readonly statuts = STATUTS_DOSSIER_EXAMEN;
  readonly libellesResultat = RESULTATS_EXAMEN;
  readonly resultats: ResultatExamen[] = ['ADMIS', 'AJOURNE', 'ABSENT'];
  readonly jour = aujourdhui();
  filieres: FiliereDto[] = [];
  vue: Vue = '';
  recherche = '';
  coches = new Set<string>();
  ouvert = '';
  fiche = { filiereId: '', centre: '', numeroPlace: '', remarque: '' };
  /** Saisie des résultats : ce qui est écrit à l'écran, par candidat. */
  saisie: Record<string, { resultat: ResultatExamen | ''; mention: string }> | null = null;
  envoiLe = aujourdhui();
  envoi = false;
  occupe = false;

  constructor(private service: ExamensEcoleService, private filieresService: FiliereService) {}

  ngOnInit(): void {
    this.filieresService.findAll().subscribe({ next: (f) => (this.filieres = f), error: () => undefined });
  }

  ngOnChanges(): void {
    const presents = new Set(this.donnees.candidats.map((c) => c.id));
    this.coches = new Set([...this.coches].filter((id) => presents.has(id)));
  }

  compter(statut: StatutDossierExamen): number {
    return this.donnees.candidats.filter((c) => c.statut === statut).length;
  }

  get vues(): { cle: Vue; libelle: string; nombre: number }[] {
    const cles: StatutDossierExamen[] = ['ANOMALIE', 'A_VERIFIER', 'COMPLET', 'TRANSMIS'];
    return [{ cle: '', libelle: 'Tous', nombre: this.donnees.candidats.length }, ...cles.map((c) => ({ cle: c, libelle: STATUTS_DOSSIER_EXAMEN[c].libelle, nombre: this.compter(c) })).filter((v) => v.nombre || v.cle === this.vue)];
  }

  get visibles(): CandidatDto[] {
    const mot = sansAccents(this.recherche);
    return this.donnees.candidats.filter((c) => (!this.vue || c.statut === this.vue) && (!mot || sansAccents(`${c.prenom} ${c.nom} ${c.prenom} ${c.matricule}`).includes(mot)));
  }

  get choisis(): CandidatDto[] {
    return this.donnees.candidats.filter((c) => this.coches.has(c.id));
  }

  get tousCoches(): boolean {
    return this.visibles.length > 0 && this.visibles.every((c) => this.coches.has(c.id));
  }

  cocher(id: string, oui: boolean): void {
    if (oui) this.coches.add(id);
    else this.coches.delete(id);
  }

  cocherTout(oui: boolean): void {
    this.visibles.forEach((c) => this.cocher(c.id, oui));
  }

  private lancer(action: Observable<unknown>, titre: string): void {
    this.occupe = true;
    executer(action, () => {
      this.occupe = false;
      this.envoi = false;
      this.coches.clear();
      Swal.fire({ icon: 'success', title: titre, timer: 1500, showConfirmButton: false });
      this.ecrit.emit();
    }, () => (this.occupe = false));
  }

  actualiser(): void {
    this.lancer(this.service.actualiser(this.donnees.session.id), 'Liste mise à jour');
  }

  identites(): void {
    const ids = this.choisis.filter((c) => c.aComparer).map((c) => c.id);
    confirmer(`Avez-vous comparé ${ids.length} identité(s) à l'acte de naissance ?`, 'Oui, tout est pareil', 'Nom, prénom, date et lieu de naissance. Si la fiche change ensuite, il faudra comparer de nouveau.').subscribe(() =>
      this.lancer(this.service.verifierIdentite(this.donnees.session.id, ids), 'Identités comparées')
    );
  }

  get aComparer(): number {
    return this.choisis.filter((c) => c.aComparer).length;
  }

  transmettre(): void {
    const incomplets = this.choisis.filter((c) => c.statut === 'ANOMALIE' || c.statut === 'A_VERIFIER').length, ids = this.choisis.map((c) => c.id);
    const faire = (malgreTout: boolean): void => this.lancer(this.service.transmettre(this.donnees.session.id, ids, this.envoiLe, malgreTout), 'Envoi noté');
    if (incomplets) confirmer(`${incomplets} dossier(s) ne sont pas complets`, 'Noter quand même', 'Le centre peut les refuser.').subscribe(() => faire(true));
    else faire(false);
  }

  annulerEnvoi(c: CandidatDto): void {
    confirmer(`Annuler l'envoi du dossier de ${c.prenom} ${c.nom} ?`, "Annuler l'envoi").subscribe(() => this.lancer(this.service.annulerTransmission(this.donnees.session.id, [c.id]), 'Envoi annulé'));
  }

  voir(c: CandidatDto): void {
    this.ouvert = this.ouvert === c.id ? '' : c.id;
    this.fiche = { filiereId: c.filiereId ?? '', centre: c.centre ?? '', numeroPlace: c.numeroPlace ?? '', remarque: c.remarque ?? '' };
  }

  enregistrer(c: CandidatDto): void {
    const f = this.fiche;
    this.lancer(this.service.modifierCandidat(this.donnees.session.id, c.id, { filiereId: f.filiereId || null, centre: f.centre === this.donnees.session.centre ? null : f.centre || null, numeroPlace: f.numeroPlace || null, remarque: f.remarque || null }), 'Dossier enregistré');
    this.ouvert = '';
  }

  // --- Résultats ---

  saisir(): void {
    this.saisie = Object.fromEntries(this.donnees.candidats.map((c) => [c.id, { resultat: c.resultat ?? '', mention: c.mention ?? '' }]));
  }

  enregistrerResultats(): void {
    const s = this.saisie as Record<string, { resultat: ResultatExamen | ''; mention: string }>;
    const changes = this.donnees.candidats.filter((c) => s[c.id].resultat !== (c.resultat ?? '') || s[c.id].mention !== (c.mention ?? ''));
    if (!changes.length) {
      this.saisie = null;
      return;
    }
    this.occupe = true;
    executer(this.service.saisirResultats(this.donnees.session.id, changes.map((c) => ({ candidatId: c.id, resultat: s[c.id].resultat || null, mention: s[c.id].mention || null }))), () => {
      this.occupe = false;
      this.saisie = null;
      Swal.fire({ icon: 'success', title: 'Résultats enregistrés', text: 'Les propositions de fin d’année de ces élèves suivront le résultat officiel.' });
      this.ecrit.emit();
    }, () => (this.occupe = false));
  }

  document(format: 'pdf' | 'excel'): void {
    this.service.document(`${this.donnees.session.id}/candidats/${format}`, this.donnees.session.libelle);
  }
}

const sansAccents = (t: string): string => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();

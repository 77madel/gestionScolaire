import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, catchError, concat, finalize, map, of, switchMap, toArray } from 'rxjs';
import Swal from 'sweetalert2';
import { EleveDto, EleveService, FORMULAIRE, RessemblanceDto, StatutDossier, StatutScolarite, TuteurService } from '@core';
import { ChoixFichierComponent } from '../../partage/choix-fichier.component';
import { DoublonsComponent } from '../../partage/doublons.component';
import { ResponsablesComponent } from './responsables.component';

const COTE_PHOTO = 800;

/** Dossier permanent d'un élève : identité, parents, accord de la famille, photo et responsables (INS-01, 03, 05, 13). */
@Component({
  selector: 'app-eleve-form',
  imports: [FORMULAIRE, RouterLink, ChoixFichierComponent, DoublonsComponent, ResponsablesComponent],
  templateUrl: './eleve-form.component.html',
  styleUrls: ['../../_ui-ecole.scss', './eleve-form.component.scss'],
})
export class EleveFormComponent implements OnInit, OnDestroy {
  @ViewChild(ResponsablesComponent) responsables?: ResponsablesComponent;

  eleve: Partial<EleveDto> = {
    nom: '', prenom: '', dateNaissance: '', sexe: undefined, nationalite: 'Malienne', naissanceApproximative: false, accordDonnees: null, accordPhoto: null,
    statutScolarite: StatutScolarite.EN_ATTENTE_DECISION,
  };
  annee: number | null = null;
  eleveId: string | null = null;
  doublons: RessemblanceDto[] = [];
  enregistrement = false;
  erreur = '';
  photoUrl: string | null = null;
  photo: File | null = null;
  photoEnCours = false;

  readonly StatutScolarite = StatutScolarite;
  readonly cotePhoto = COTE_PHOTO;
  readonly aujourdHui = new Date().toISOString().slice(0, 10);
  readonly anneeEnCours = new Date().getFullYear();

  constructor(private eleveService: EleveService, private tuteurService: TuteurService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.eleveId = id;
    this.eleveService.findById(id).subscribe({
      next: (e) => {
        this.eleve = { ...e };
        this.annee = Number(e.dateNaissance?.slice(0, 4)) || null;
        if (e.photo) this.eleveService.obtenirPhoto(id).subscribe({ next: (b) => this.montrer(b), error: () => undefined });
      },
      error: () => (this.erreur = "Impossible de charger le dossier de l'élève."),
    });
  }

  ngOnDestroy(): void {
    if (this.photoUrl) URL.revokeObjectURL(this.photoUrl);
  }

  enregistrer(): void {
    this.erreur = this.responsables?.saisie ? "Un responsable est en cours de saisie : ajoutez-le ou annulez d'abord." : '';
    if (this.erreur) return;
    if (this.eleve.naissanceApproximative) this.eleve.dateNaissance = `${this.annee}-01-01`;
    // Les ressemblances déjà montrées ont été vues : un second envoi vaut confirmation.
    if (this.eleveId || this.doublons.length) {
      this.poursuivre();
      return;
    }
    this.enregistrement = true;
    const e = this.eleve;
    this.eleveService
      .chercherDoublons({
        nom: e.nom ?? '', prenom: e.prenom ?? '', dateNaissance: e.dateNaissance ?? '', naissanceApproximative: !!e.naissanceApproximative, nomPere: e.nomPere, nomMere: e.nomMere,
        telephones: (this.responsables?.liste ?? []).map((t) => t.telephone ?? ''),
      })
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: (d) => {
          this.doublons = d;
          if (!d.length) this.poursuivre();
          else window.scrollTo({ top: 0, behavior: 'smooth' });
        },
        error: (err: Error) => (this.erreur = err.message),
      });
  }

  private poursuivre(): void {
    this.enregistrement = true;
    const e: Partial<EleveDto> = {
      ...this.eleve,
      email: this.eleve.email?.trim() || null,
      dateInscriptionInitiale: this.eleve.dateInscriptionInitiale ?? this.aujourdHui,
      statutDossier: this.eleve.statutDossier ?? StatutDossier.EN_ATTENTE,
      utilisateurId: null,
    };
    if (this.eleveId) {
      this.eleveService
        .update(this.eleveId, e)
        .pipe(finalize(() => (this.enregistrement = false)))
        .subscribe({ next: () => this.router.navigate(['/ecole/eleves', this.eleveId, 'fiche']), error: (err: Error) => (this.erreur = err.message) });
      return;
    }
    this.eleveService
      .create(e)
      .pipe(
        switchMap((cree) => this.completer(cree.id).pipe(map((echecs) => ({ cree, echecs })))),
        finalize(() => (this.enregistrement = false))
      )
      .subscribe({ next: ({ cree, echecs }) => this.terminer(cree, echecs), error: (err: Error) => (this.erreur = err.message) });
  }

  /** L'un après l'autre : un seul contact principal, et un parent saisi deux fois se retrouve. Renvoie ce qui n'a pas pu être enregistré. */
  private completer(id: string): Observable<string[]> {
    const essai = (nom: string, action: Observable<unknown>) =>
      action.pipe(map(() => ''), catchError((e: Error) => of(`${nom} : ${e.message}`)));
    const taches = (this.responsables?.liste ?? []).map((t) => essai(`${t.prenom} ${t.nom}`, this.tuteurService.create({ ...t, eleveId: id })));
    if (this.photo) taches.push(essai('Photo', this.eleveService.uploaderPhoto(id, this.photo)));
    return concat(...taches).pipe(toArray(), map((r) => r.filter(Boolean)));
  }

  private terminer(cree: EleveDto, echecs: string[]): void {
    Swal.fire({
      icon: echecs.length ? 'warning' : 'success',
      title: `${cree.prenom} ${cree.nom}, matricule ${cree.matricule}`,
      text: echecs.length ? `L'élève est créé, mais il reste à compléter sa fiche. ${echecs.join(' ')}` : "Le dossier est créé. Voulez-vous l'inscrire dans une classe maintenant ?",
      showCancelButton: !echecs.length,
      confirmButtonText: echecs.length ? 'Compléter la fiche' : "L'inscrire",
      cancelButtonText: 'Plus tard',
    }).then((r) => {
      if (echecs.length) this.router.navigate(['/ecole/eleves', cree.id]);
      else if (r.isConfirmed) this.router.navigate(['/ecole/inscriptions/nouveau'], { queryParams: { eleve: cree.id } });
      else this.router.navigate(['/ecole/eleves']);
    });
  }

  choisirPhoto(fichier: File): void {
    if (!this.eleveId) {
      this.montrer(fichier);
      this.photo = fichier;
      return;
    }
    this.photoEnCours = true;
    this.eleveService
      .uploaderPhoto(this.eleveId, fichier)
      .pipe(
        switchMap((e) => this.eleveService.obtenirPhoto(e.id)),
        finalize(() => (this.photoEnCours = false))
      )
      .subscribe({ next: (recadree) => this.montrer(recadree), error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Photo non enregistrée', text: e.message }) });
  }

  private montrer(image: Blob): void {
    if (this.photoUrl) URL.revokeObjectURL(this.photoUrl);
    this.photoUrl = URL.createObjectURL(image);
  }

  get accordRepondu(): boolean {
    return this.eleve.accordDonnees != null || this.eleve.accordPhoto != null;
  }
}

import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, forkJoin, of } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import {
  AbsenceDto,
  AbsenceService,
  AnneeScolaireService,
  AuthService,
  BulletinsEcoleService,
  HistoriqueBulletinDto,
  STATUTS_BULLETIN,
  ChangementClasseDto,
  CarteEleveDto,
  CarteEleveService,
  ClasseDto,
  ClasseService,
  DroitEcole,
  DroitsEcoleService,
  EleveDto,
  EleveService,
  executer,
  FORMULAIRE,
  FaitDto,
  InscriptionDto,
  InscriptionService,
  LettreAvertissementDto,
  LettreAvertissementService,
  montrerDocument,
  naissance,
  FRAIS,
  FraisService,
  MODES,
  RecuDto,
  PieceJustificativeDto,
  PieceJustificativeService,
  PIECES,
  Role,
  SanteEleveDto,
  SiDroitEcoleDirective,
  SortieEleveDto,
  SortieEleveService,
  STATUTS_PIECE,
  TuteurDto,
  TuteurService,
  TYPES_INSCRIPTION,
  VieClassesService,
  VieScolaireService,
  STATUTS_FAIT,
  TYPES_FAIT,
  TYPES_SANCTION,
  estAdmis,
} from '@core';
import Swal from 'sweetalert2';
import { DocumentsEleveComponent } from '../../documents/documents-eleve.component';
import { changerDeClasse } from '../../partage/changer-classe';
import { StatutDossierComponent } from '../../partage/statut-dossier.component';

type Onglet = 'identite' | 'tuteurs' | 'scolarite' | 'absences' | 'resultats' | 'paiements' | 'carte' | 'documents' | 'certificats' | 'discipline' | 'sante';

/** Fiche complète, en lecture seule, consultée depuis la liste des élèves - cf. demande "cliquer pour voir toutes les informations". */
@Component({
  selector: 'app-eleve-fiche',
  imports: [SiDroitEcoleDirective, CommonModule, FORMULAIRE, RouterLink, FeatherModule, StatutDossierComponent, DocumentsEleveComponent],
  templateUrl: './eleve-fiche.component.html',
  styleUrls: ['./eleve-fiche.component.scss'],
})
export class EleveFicheComponent implements OnInit, OnDestroy {
  ongletActif: Onglet = 'identite';

  eleve: EleveDto | null = null;
  photoDataUrl: string | null = null;
  chargement = true;
  erreur = '';
  anneeLibelle = '';

  tuteurs: TuteurDto[] = [];
  historiqueInscriptions: InscriptionDto[] = [];
  changements: ChangementClasseDto[] = [];
  /** Inscription de l'année en cours, si l'élève suit les cours. */
  inscriptionActuelle: InscriptionDto | undefined;
  classesParId = new Map<string, ClasseDto>();
  absences: AbsenceDto[] = [];
  bulletins: HistoriqueBulletinDto[] = [];
  readonly statutsBulletin = STATUTS_BULLETIN;
  readonly modes = MODES;
  paiements: RecuDto[] = [];
  cartes: CarteEleveDto[] = [];
  pieces: PieceJustificativeDto[] = [];
  sortie: SortieEleveDto | null = null;
  incidents: FaitDto[] = [];
  readonly typesFait = TYPES_FAIT;
  readonly statutsFait = STATUTS_FAIT;
  readonly sanctionsFait = TYPES_SANCTION;
  lettres: LettreAvertissementDto[] = [];
  /** Santé : lue seulement quand la direction ouvre l'onglet. */
  sante: SanteEleveDto | null = null;
  readonly direction: boolean;
  /** Faux pour l'économe : il reconnaît l'élève, il ne lit pas le dossier de la famille. */
  readonly dossier: boolean;
  readonly naissance = naissance;
  readonly types = TYPES_INSCRIPTION;
  readonly libellesPiece = PIECES;
  readonly statutsPiece = STATUTS_PIECE;

  constructor(
    private route: ActivatedRoute,
    private eleveService: EleveService,
    private anneeScolaireService: AnneeScolaireService,
    private tuteurService: TuteurService,
    private inscriptionService: InscriptionService,
    private classeService: ClasseService,
    private absenceService: AbsenceService,
    private bulletinService: BulletinsEcoleService,
    private fraisService: FraisService,
    private carteService: CarteEleveService,
    private pieceService: PieceJustificativeService,
    private sortieService: SortieEleveService,
    private incidentService: VieScolaireService,
    private lettreService: LettreAvertissementService,
    private droitsEcole: DroitsEcoleService,
    private vieClasses: VieClassesService,
    auth: AuthService,
  ) {
    this.dossier = droitsEcole.peut('ELEVES_DOSSIER');
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') as string;

    this.eleveService.findById(id).subscribe({
      next: (eleve) => {
        this.eleve = eleve;
        if (eleve.photo) this.chargerPhoto(id);
        this.chargerDonnees(id);
      },
      error: () => {
        this.erreur = 'Élève introuvable.';
        this.chargement = false;
      },
    });
  }

  private chargerPhoto(id: string): void {
    this.eleveService.obtenirPhoto(id).subscribe({
      next: (blob) => (this.photoDataUrl = URL.createObjectURL(blob)),
      error: () => (this.photoDataUrl = null),
    });
  }

  private chargerDonnees(id: string): void {
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeLibelle = annee.libelle;
        forkJoin({
          tuteurs: this.siOuvert('ELEVES_DOSSIER', this.tuteurService.findByEleve(id), [] as TuteurDto[]),
          historique: this.inscriptionService.historiqueEleve(id, { size: 50 }).pipe(catchError(() => of({ content: [] as InscriptionDto[] } as any))),
          absences: this.siOuvert('ABSENCES_VOIR', this.absenceService.findByEleve(id, annee.dateDebut, annee.dateFin, { size: 200 }), { content: [] as AbsenceDto[] } as any),
          bulletins: this.siOuvert('NOTES_VOIR', this.bulletinService.deLEleve(id), [] as HistoriqueBulletinDto[]),
          paiements: this.siOuvert('PAIEMENTS_ENCAISSER', this.fraisService.recus(id, annee.id), [] as RecuDto[]),
          cartes: this.siOuvert('CARTES_VOIR', this.carteService.historique(id), [] as CarteEleveDto[]),
          sortie: this.siOuvert('ELEVES_DOSSIER', this.sortieService.findByEleve(id), null as SortieEleveDto | null),
          incidents: this.siOuvert('DISCIPLINE_VOIR', this.incidentService.faitsDeLEleve(id), [] as FaitDto[]),
          changements: this.siOuvert('ELEVES_DOSSIER', this.vieClasses.changements(id), [] as ChangementClasseDto[]),
          lettres: this.siOuvert('ABSENCES_VOIR', this.lettreService.findByEleve(id), [] as LettreAvertissementDto[]),
        }).subscribe((resultats) => {
          this.tuteurs = resultats.tuteurs;
          this.historiqueInscriptions = (resultats.historique.content ?? []).sort(
            (a: InscriptionDto, b: InscriptionDto) => b.dateInscription.localeCompare(a.dateInscription),
          );
          this.absences = (resultats.absences.content ?? []).sort((a: AbsenceDto, b: AbsenceDto) => b.date.localeCompare(a.date));
          this.bulletins = resultats.bulletins;
          this.paiements = resultats.paiements;
          this.cartes = resultats.cartes;
          this.sortie = resultats.sortie;
          this.incidents = resultats.incidents;
          this.lettres = resultats.lettres;

          this.inscriptionActuelle = this.historiqueInscriptions.find((i) => i.anneeScolaireId === annee.id && estAdmis(i.statut));
          this.changements = resultats.changements;
          this.resoudreClasses();
          this.chargerPieces();
          this.chargement = false;
        });
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargement = false;
      },
    });
  }

  changerClasse(): void {
    const i = this.inscriptionActuelle as InscriptionDto, eleve = this.eleve as EleveDto;
    executer(
      this.classeService.findByAnneeScolaire(i.anneeScolaireId, { size: 200 }).pipe(switchMap((p) => changerDeClasse(this.vieClasses, i, `${eleve.prenom} ${eleve.nom}`, p.content, this.direction))),
      () => this.chargerDonnees(eleve.id)
    );
  }

  /** Ce que le compte n'a pas le droit de lire n'est pas demandé : un refus s'inscrirait au journal. */
  private siOuvert<T>(droit: DroitEcole, lecture: Observable<T>, vide: T): Observable<T> {
    return this.droitsEcole.peut(droit) ? lecture.pipe(catchError(() => of(vide))) : of(vide);
  }

  /** Résout les noms de classe référencés par l'historique d'inscriptions (ids distincts seulement). */
  private resoudreClasses(): void {
    const idsDistincts = [...new Set(this.historiqueInscriptions.map((i) => i.classeId))];
    idsDistincts.forEach((classeId) => {
      this.classeService.findById(classeId).subscribe({
        next: (classe) => this.classesParId.set(classeId, classe),
        error: () => undefined,
      });
    });
  }

  /** Pièces justificatives rattachées au dossier d'inscription le plus récent. */
  private chargerPieces(): void {
    const derniereInscription = this.historiqueInscriptions[0];
    if (!derniereInscription || !this.droitsEcole.peut('INSCRIRE')) return;
    this.pieceService.findByInscription(derniereInscription.id).subscribe({
      next: (pieces) => (this.pieces = pieces),
      error: () => (this.pieces = []),
    });
  }

  ngOnDestroy(): void {
    if (this.photoDataUrl) URL.revokeObjectURL(this.photoDataUrl);
  }

  verOnglet(onglet: Onglet): void {
    this.ongletActif = onglet;
    if (onglet === 'sante' && !this.sante && this.eleve) executer(this.eleveService.sante(this.eleve.id), (sante) => (this.sante = sante));
  }

  enregistrerSante(): void {
    if (!this.eleve || !this.sante) return;
    executer(this.eleveService.enregistrerSante(this.eleve.id, this.sante), (sante) => {
      this.sante = sante;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1200, showConfirmButton: false });
    });
  }

  reponse(accord: boolean | null | undefined): string {
    return accord == null ? 'pas encore demandé' : accord ? 'oui' : 'non';
  }

  droits(t: TuteurDto): string {
    return [t.recoitBulletin && 'bulletins', t.recoitAlertes && 'alertes', t.responsablePaiement && 'paiement'].filter(Boolean).join(', ') || 'aucun';
  }

  nomClasse(classeId: string): string {
    return this.classesParId.get(classeId)?.nom ?? '…';
  }

  initiales(): string {
    return `${this.eleve?.prenom?.[0] ?? ''}${this.eleve?.nom?.[0] ?? ''}`.toUpperCase();
  }

  telechargerCarte(carte: CarteEleveDto): void {
    this.carteService.telecharger(carte.id, `carte-${this.eleve?.matricule}-v${carte.numeroVersion}.pdf`);
  }

  voirBulletin(b: HistoriqueBulletinDto): void {
    this.bulletinService.montrer(b.bulletin.id, b.bulletin.eleve);
  }

  voirPiece(piece: PieceJustificativeDto): void {
    executer(this.pieceService.previsualiser(piece.id), (contenu) => montrerDocument(contenu, piece.nomFichierOriginal));
  }

  voirDocumentSortie(): void {
    if (!this.sortie) return;
    this.sortieService.obtenirDocument(this.sortie.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        window.open(url, '_blank');
        setTimeout(() => window.URL.revokeObjectURL(url), 60000);
      },
    });
  }

  telechargerLettre(lettre: LettreAvertissementDto): void {
    this.lettreService.telechargerPdf(lettre.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = `lettre-avertissement-${this.eleve?.matricule}.pdf`;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
    });
  }

  objetDuRecu(r: RecuDto): string {
    return r.parts.map((p) => FRAIS[p.type]).join(' + ');
  }
}

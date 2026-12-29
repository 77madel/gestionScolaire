import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import {
  AbsenceDto,
  AbsenceService,
  AnneeScolaireService,
  BulletinDto,
  BulletinService,
  CarteEleveDto,
  CarteEleveService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  IncidentDisciplineDto,
  IncidentDisciplineService,
  InscriptionDto,
  LettreAvertissementDto,
  LettreAvertissementService,
  PaiementScolariteDto,
  PaiementScolariteService,
  PieceJustificativeDto,
  PieceJustificativeService,
  SortieEleveDto,
  SortieEleveService,
  TuteurDto,
  TuteurService,
  InscriptionService,
  AuthService,
  FORMULAIRE,
  PIECES,
  Role,
  STATUTS_PIECE,
  SanteEleveDto,
  TYPES_INSCRIPTION,
  executer,
  montrerDocument,
  naissance,
} from '@core';
import Swal from 'sweetalert2';
import { StatutDossierComponent } from '../../partage/statut-dossier.component';

type Onglet = 'identite' | 'tuteurs' | 'scolarite' | 'absences' | 'resultats' | 'paiements' | 'carte' | 'documents' | 'discipline' | 'sante';

/** Fiche complète, en lecture seule, consultée depuis la liste des élèves - cf. demande "cliquer pour voir toutes les informations". */
@Component({
  selector: 'app-eleve-fiche',
  imports: [CommonModule, FORMULAIRE, RouterLink, FeatherModule, StatutDossierComponent],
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
  classesParId = new Map<string, ClasseDto>();
  absences: AbsenceDto[] = [];
  bulletins: BulletinDto[] = [];
  paiements: PaiementScolariteDto[] = [];
  cartes: CarteEleveDto[] = [];
  pieces: PieceJustificativeDto[] = [];
  sortie: SortieEleveDto | null = null;
  incidents: IncidentDisciplineDto[] = [];
  lettres: LettreAvertissementDto[] = [];
  /** Santé : lue seulement quand la direction ouvre l'onglet. */
  sante: SanteEleveDto | null = null;
  readonly direction: boolean;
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
    private bulletinService: BulletinService,
    private paiementService: PaiementScolariteService,
    private carteService: CarteEleveService,
    private pieceService: PieceJustificativeService,
    private sortieService: SortieEleveService,
    private incidentService: IncidentDisciplineService,
    private lettreService: LettreAvertissementService,
    auth: AuthService,
  ) {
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
          tuteurs: this.tuteurService.findByEleve(id).pipe(catchError(() => of([] as TuteurDto[]))),
          historique: this.inscriptionService.historiqueEleve(id, { size: 50 }).pipe(catchError(() => of({ content: [] as InscriptionDto[] } as any))),
          absences: this.absenceService.findByEleve(id, annee.dateDebut, annee.dateFin, { size: 200 }).pipe(catchError(() => of({ content: [] as AbsenceDto[] } as any))),
          bulletins: this.bulletinService.findByEleve(id, { size: 50 }).pipe(catchError(() => of({ content: [] as BulletinDto[] } as any))),
          paiements: this.paiementService.findByEleveEtAnnee(id, annee.id).pipe(catchError(() => of([] as PaiementScolariteDto[]))),
          cartes: this.carteService.historique(id).pipe(catchError(() => of([] as CarteEleveDto[]))),
          sortie: this.sortieService.findByEleve(id).pipe(catchError(() => of(null as SortieEleveDto | null))),
          incidents: this.incidentService.findByEleve(id).pipe(catchError(() => of([] as IncidentDisciplineDto[]))),
          lettres: this.lettreService.findByEleve(id).pipe(catchError(() => of([] as LettreAvertissementDto[]))),
        }).subscribe((resultats) => {
          this.tuteurs = resultats.tuteurs;
          this.historiqueInscriptions = (resultats.historique.content ?? []).sort(
            (a: InscriptionDto, b: InscriptionDto) => b.dateInscription.localeCompare(a.dateInscription),
          );
          this.absences = (resultats.absences.content ?? []).sort((a: AbsenceDto, b: AbsenceDto) => b.date.localeCompare(a.date));
          this.bulletins = (resultats.bulletins.content ?? []).sort((a: BulletinDto, b: BulletinDto) => b.dateGeneration.localeCompare(a.dateGeneration));
          this.paiements = resultats.paiements;
          this.cartes = resultats.cartes;
          this.sortie = resultats.sortie;
          this.incidents = resultats.incidents;
          this.lettres = resultats.lettres;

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
    if (!derniereInscription) return;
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

  telechargerBulletin(bulletin: BulletinDto): void {
    this.bulletinService.telecharger(bulletin.id, `bulletin-${this.eleve?.matricule}.pdf`);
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
}

import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { EleveService } from '../../core/service/eleve.service';
import { bornesNaissance } from '../bornes-dates';
import { executer } from '../confirmation';
import { TYPES_DOCUMENT } from '../diplomes/diplomes.model';
import { Droit } from '../droits/droits.model';
import { ComptesEtudiantComponent } from '../finances/comptes-etudiant.component';
import { MonCompteDto } from '../finances/finances.model';
import { FinancesService } from '../finances/finances.service';
import { MonResultatDto } from '../jurys/jurys.model';
import { ResultatsPubliesComponent } from '../jurys/resultats-publies.component';
import { LIBELLES_LIEN_GARANT, LIBELLES_MOTIF_DEPART, STATUTS_INSCRIPTION } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { CHAMPS_IDENTITE, ContactsSaisieDto, DocumentDossierDto, DossierDto, IdentiteSaisieDto, ModificationDto, PieceDossierDto, etiquetteDossier } from './dossiers.model';
import { DossiersService } from './dossiers.service';
import { PiecesDossierComponent } from './pieces-dossier.component';
import { SanctionsDossierComponent } from './sanctions-dossier.component';

type Onglet = 'identite' | 'etudes' | 'resultats' | 'paiements' | 'documents' | 'pieces' | 'sanctions' | 'historique';

/** Droit qui ouvre chaque partie ; les deux premières viennent avec le dossier. */
const ONGLETS: { code: Onglet; libelle: string; droit?: Droit }[] = [
  { code: 'identite', libelle: 'Identité' },
  { code: 'etudes', libelle: 'Études' },
  { code: 'resultats', libelle: 'Résultats', droit: 'JURYS_VOIR' },
  { code: 'paiements', libelle: 'Paiements', droit: 'FINANCES_VOIR' },
  { code: 'documents', libelle: 'Attestations et diplômes', droit: 'DIPLOMES_VOIR' },
  { code: 'pieces', libelle: 'Pièces', droit: 'ETUDIANTS_MODIFIER' },
  { code: 'sanctions', libelle: 'Sanctions', droit: 'SANCTIONS_GERER' },
  { code: 'historique', libelle: 'Changements', droit: 'ETUDIANTS_MODIFIER' },
];

/** Tout ce que l'université sait d'un étudiant, chaque partie selon les droits du compte (EF-DOS-01, EF-DOS-02). */
@Component({
  selector: 'app-dossier',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ComptesEtudiantComponent, ResultatsPubliesComponent, PiecesDossierComponent, SanctionsDossierComponent],
  templateUrl: './dossier.component.html',
  styleUrls: ['../universite.scss'],
})
export class DossierComponent implements OnInit, OnDestroy {
  dossier: DossierDto | null = null;
  photo = '';
  onglet: Onglet = 'identite';
  resultats: MonResultatDto[] | null = null;
  paiements: MonCompteDto[] | null = null;
  documents: DocumentDossierDto[] | null = null;
  historique: ModificationDto[] | null = null;
  /** Pièces que l'on peut citer pour prouver un changement d'identité. */
  preuves: PieceDossierDto[] = [];
  identite: IdentiteSaisieDto | null = null;
  contacts: ContactsSaisieDto | null = null;
  email: string | null = null;
  envoi = false;
  erreur = '';
  readonly naissance = bornesNaissance();
  readonly etiquette = etiquetteDossier;
  readonly liens = LIBELLES_LIEN_GARANT;
  readonly motifs = LIBELLES_MOTIF_DEPART;
  readonly statuts = STATUTS_INSCRIPTION;
  readonly typesDocument = TYPES_DOCUMENT;
  readonly champs = CHAMPS_IDENTITE;

  constructor(readonly service: DossiersService, readonly finances: FinancesService, readonly scolarite: ScolariteService, private eleves: EleveService, private route: ActivatedRoute) {}

  get onglets(): typeof ONGLETS {
    return ONGLETS.filter((o) => !o.droit || this.scolarite.peut(o.droit));
  }

  /** Un dossier archivé se lit, mais ne se change plus. */
  get modifiable(): boolean {
    return !this.dossier?.archiveLe && this.scolarite.peut('ETUDIANTS_MODIFIER');
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.service.dossier(id).subscribe({
      next: (d) => {
        this.dossier = d;
        if (d.photo) this.eleves.obtenirPhoto(id).subscribe({ next: (b) => (this.photo = URL.createObjectURL(b)), error: () => undefined });
        const demande = this.onglets.find((o) => o.code === this.route.snapshot.queryParamMap.get('partie'));
        if (demande) this.ouvrir(demande.code);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ngOnDestroy(): void {
    if (this.photo) URL.revokeObjectURL(this.photo);
  }

  ouvrir(onglet: Onglet): void {
    this.onglet = onglet;
    this.erreur = '';
    const id = this.dossier!.id;
    const error = (e: Error) => (this.erreur = e.message);
    if (onglet === 'resultats') this.service.resultats(id).subscribe({ next: (r) => (this.resultats = r), error });
    if (onglet === 'paiements') this.service.paiements(id).subscribe({ next: (p) => (this.paiements = p), error });
    if (onglet === 'documents') this.service.documents(id).subscribe({ next: (d) => (this.documents = d), error });
    if (onglet === 'historique') this.service.historique(id).subscribe({ next: (h) => (this.historique = h), error });
  }

  modifierIdentite(): void {
    this.fermer();
    this.lancer(this.service.pieces(this.dossier!.id), (pieces) => {
      this.preuves = pieces.filter((p) => !p.candidature && p.etat !== 'REMPLACEE');
      const { nom, prenom, dateNaissance, lieuNaissance, sexe } = this.dossier!.identite;
      this.identite = { nom, prenom, dateNaissance, lieuNaissance, sexe, motif: '', pieceId: null };
    });
  }

  modifierContacts(): void {
    this.fermer();
    const { nationalite, adresse, telephone, email } = this.dossier!.identite;
    this.contacts = { nationalite, adresse, telephone, email };
  }

  demanderCompte(): void {
    this.fermer();
    this.email = this.dossier!.compte?.email ?? this.dossier!.identite.email ?? '';
  }

  fermer(): void {
    this.identite = null;
    this.contacts = null;
    this.email = null;
  }

  enregistrerIdentite(): void {
    this.lancer(this.service.corriger(this.dossier!.id, this.identite!), (d) => this.enregistre(d, 'Identité corrigée'));
  }

  enregistrerContacts(): void {
    this.lancer(this.service.changerContacts(this.dossier!.id, this.contacts!), (d) => this.enregistre(d, 'Coordonnées enregistrées'));
  }

  ouvrirCompte(): void {
    const email = this.email!.trim();
    this.lancer(this.service.ouvrirCompte(this.dossier!.id, email), (d) => this.enregistre(d, 'Compte ouvert', `Un courriel part à ${email} avec un lien pour choisir son mot de passe.`));
  }

  private enregistre(dossier: DossierDto, title: string, text = ''): void {
    this.dossier = dossier;
    this.fermer();
    Swal.fire({ icon: 'success', title, text });
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}

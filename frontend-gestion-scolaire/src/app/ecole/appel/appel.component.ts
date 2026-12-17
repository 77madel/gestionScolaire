import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireService,
  ClasseService,
  ClasseDto,
  MatiereService,
  MatiereDto,
  SalleService,
  SalleDto,
  EnseignantService,
  EnseignantDto,
  CreneauEdtService,
  CreneauEdtDto,
  InscriptionService,
  EleveService,
  EleveDto,
  AbsenceService,
  AuthService,
  Role,
  TypeAbsence,
} from '@core';
import Swal from 'sweetalert2';

type StatutAppel = 'PRESENT' | 'ABSENT' | 'RETARD';

interface LigneAppel {
  eleveId: string;
  eleve: EleveDto | null;
  statut: StatutAppel;
  motif: string;
  enregistrement: boolean;
}

@Component({
  selector: 'app-appel',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './appel.component.html',
  styleUrls: ['./appel.component.scss'],
})
export class AppelComponent implements OnInit {
  private anneeScolaireId = '';
  enseignantId = '';
  estEnseignant = false;

  enseignants: EnseignantDto[] = [];
  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];

  creneauxDuJour: CreneauEdtDto[] = [];
  creneauSelectionne: CreneauEdtDto | null = null;
  lignes: LigneAppel[] = [];

  chargementInitial = true;
  chargementCreneaux = false;
  chargementRoster = false;
  erreur = '';

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private salleService: SalleService,
    private enseignantService: EnseignantService,
    private creneauEdtService: CreneauEdtService,
    private inscriptionService: InscriptionService,
    private eleveService: EleveService,
    private absenceService: AbsenceService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });

    const session = this.authService.sessionValue;
    this.estEnseignant = session?.role === Role.ENSEIGNANT;

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => (this.classes = p.content) });

        if (this.estEnseignant && session) {
          this.enseignantService.findParUtilisateur(session.userId).subscribe({
            next: (enseignant) => {
              this.enseignantId = enseignant.id;
              this.chargementInitial = false;
              this.chargerCreneauxDuJour();
            },
            error: () => {
              this.erreur = "Aucun profil enseignant n'est lié à votre compte.";
              this.chargementInitial = false;
            },
          });
        } else {
          this.enseignantService.findAll({ size: 200 }).subscribe({
            next: (p) => {
              this.enseignants = p.content;
              this.chargementInitial = false;
            },
          });
        }
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementInitial = false;
      },
    });
  }

  changerEnseignant(): void {
    this.creneauSelectionne = null;
    this.lignes = [];
    if (this.enseignantId) this.chargerCreneauxDuJour();
  }

  chargerCreneauxDuJour(): void {
    this.chargementCreneaux = true;
    this.creneauEdtService.findAujourdhuiEnseignant(this.enseignantId, this.anneeScolaireId).subscribe({
      next: (creneaux) => {
        this.creneauxDuJour = creneaux.sort((a, b) => a.heureDebut.localeCompare(b.heureDebut));
        this.chargementCreneaux = false;
      },
      error: () => {
        this.erreur = "Impossible de charger les cours du jour.";
        this.chargementCreneaux = false;
      },
    });
  }

  libelleMatiere(id: string): string {
    return this.matieres.find((m) => m.id === id)?.libelle ?? '-';
  }

  libelleSalle(id: string): string {
    return this.salles.find((s) => s.id === id)?.nom ?? '-';
  }

  libelleClasse(id: string): string {
    return this.classes.find((c) => c.id === id)?.nom ?? '-';
  }

  initiales(ligne: LigneAppel): string {
    if (!ligne.eleve) return '…';
    return `${ligne.eleve.prenom?.[0] ?? ''}${ligne.eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  private dateAujourdhui(): string {
    return new Date().toISOString().substring(0, 10);
  }

  ouvrirAppel(creneau: CreneauEdtDto): void {
    this.creneauSelectionne = creneau;
    this.lignes = [];
    this.chargementRoster = true;

    this.inscriptionService.findByClasse(creneau.classeId, { size: 200, actifsUniquement: true }).subscribe({
      next: (pageInscriptions) => {
        const eleveIds = pageInscriptions.content.map((i) => i.eleveId);

        this.absenceService.findAppelExistant(creneau.id, this.dateAujourdhui()).subscribe({
          next: (existantes) => {
            this.lignes = eleveIds.map((eleveId) => {
              const existante = existantes.find((a) => a.eleveId === eleveId);
              return {
                eleveId,
                eleve: null,
                statut: existante?.type === TypeAbsence.RETARD ? 'RETARD' : existante ? 'ABSENT' : 'PRESENT',
                motif: existante?.motif ?? '',
                enregistrement: false,
              };
            });
            this.chargementRoster = false;
            this.chargerNomsEleves(eleveIds);
          },
          error: () => {
            this.erreur = "Impossible de charger l'appel déjà enregistré.";
            this.chargementRoster = false;
          },
        });
      },
      error: () => {
        this.erreur = 'Impossible de charger les élèves de cette classe.';
        this.chargementRoster = false;
      },
    });
  }

  private chargerNomsEleves(eleveIds: string[]): void {
    eleveIds.forEach((id) => {
      this.eleveService.findById(id).subscribe({
        next: (eleve) => {
          const ligne = this.lignes.find((l) => l.eleveId === id);
          if (ligne) ligne.eleve = eleve;
        },
      });
    });
  }

  fermerAppel(): void {
    this.creneauSelectionne = null;
    this.lignes = [];
  }

  /** Changer le statut d'un élève l'enregistre immédiatement dans la table absence - cf. ABS-01. */
  definirStatut(ligne: LigneAppel, statut: StatutAppel): void {
    const ancienStatut = ligne.statut;
    const ancienMotif = ligne.motif;
    ligne.statut = statut;
    if (statut === 'PRESENT') ligne.motif = '';
    this.enregistrerLigne(ligne, ancienStatut, ancienMotif);
  }

  modifierMotif(ligne: LigneAppel): void {
    this.enregistrerLigne(ligne, ligne.statut, ligne.motif);
  }

  private enregistrerLigne(ligne: LigneAppel, ancienStatut: StatutAppel, ancienMotif: string): void {
    if (!this.creneauSelectionne) return;
    const creneau = this.creneauSelectionne;
    const saisiParId = this.authService.sessionValue?.userId;
    if (!saisiParId) return;

    ligne.enregistrement = true;
    const absents = this.lignes
      .filter((l) => l.statut !== 'PRESENT')
      .map((l) => ({ eleveId: l.eleveId, type: l.statut === 'RETARD' ? TypeAbsence.RETARD : TypeAbsence.ABSENCE, motif: l.motif || undefined }));

    this.absenceService.enregistrerAppel({
      classeId: creneau.classeId,
      creneauId: creneau.id,
      date: this.dateAujourdhui(),
      saisiParId,
      absents,
    }).subscribe({
      next: () => {
        ligne.enregistrement = false;
      },
      error: (err) => {
        ligne.enregistrement = false;
        // L'enregistrement a échoué : on revient à l'état précédent pour ne pas afficher un bouton "maintenu" qui ne reflète pas la base.
        ligne.statut = ancienStatut;
        ligne.motif = ancienMotif;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'enregistrement a échoué." });
      },
    });
  }
}

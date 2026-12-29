import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AbsenceDto,
  AbsenceService,
  AlerteAssiduiteDto,
  AnneeScolaireService,
  AuthService,
  EleveDto,
  EleveService,
  IncidentDisciplineDto,
  IncidentDisciplineService,
  LettreAvertissementDto,
  LettreAvertissementService,
  MOTIFS_ABSENCE,
  PeriodeDto,
  PeriodeService,
  SiDroitEcoleDirective,
  TypeMotifAbsence,
} from '@core';
import Swal from 'sweetalert2';
import { OngletsAbsencesComponent } from '../onglets-absences.component';

function formatDateISO(date: Date): string {
  return date.toISOString().substring(0, 10);
}

@Component({
  selector: 'app-absence-list',
  standalone: true,
  imports: [OngletsAbsencesComponent, SiDroitEcoleDirective, CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './absence-list.component.html',
  styleUrls: ['./absence-list.component.scss'],
})
export class AbsenceListComponent implements OnInit {
  ongletActif: 'absences' | 'incidents' | 'lettres' = 'absences';

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  debut = formatDateISO(new Date(Date.now() - 30 * 24 * 60 * 60 * 1000));
  fin = formatDateISO(new Date());

  absences: AbsenceDto[] = [];
  chargement = false;
  erreur = '';
  justificationEnCours: string | null = null;
  uploadJustificatifEnCours: string | null = null;
  absenceCiblee: AbsenceDto | null = null;
  alerte: AlerteAssiduiteDto | null = null;
  readonly TypeMotifAbsence = TypeMotifAbsence;

  // --- Incidents disciplinaires ---
  periodes: PeriodeDto[] = [];
  periodeId = '';
  incidents: IncidentDisciplineDto[] = [];
  chargementIncidents = false;
  nouveauMotifIncident = '';
  nouvelleDateIncident = formatDateISO(new Date());
  enregistrementIncidentEnCours = false;

  // --- Lettres d'avertissement ---
  lettres: LettreAvertissementDto[] = [];
  chargementLettres = false;
  genererLettreEnCours = false;
  telechargementLettreEnCours: string | null = null;

  constructor(
    private eleveService: EleveService,
    private absenceService: AbsenceService,
    private incidentDisciplineService: IncidentDisciplineService,
    private anneeScolaireService: AnneeScolaireService,
    private periodeService: PeriodeService,
    private lettreAvertissementService: LettreAvertissementService,
    private authService: AuthService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    // Depuis « À traiter » ou « Du jour » : l'élève et l'onglet sont déjà choisis.
    const p = this.route.snapshot.queryParamMap, eleve = p.get('eleve');
    this.debut = p.get('debut') ?? this.debut;
    if (p.get('onglet') === 'lettres') this.ongletActif = 'lettres';
    if (eleve) this.eleveService.findById(eleve).subscribe({ next: (e) => this.selectionnerEleve(e) });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.periodeService.findByAnneeScolaire(annee.id).subscribe({
          next: (p) => {
            this.periodes = p;
            if (p.length) this.periodeId = p[0].id;
          },
        });
      },
    });
  }

  verOnglet(onglet: 'absences' | 'incidents' | 'lettres'): void {
    this.ongletActif = onglet;
    if (onglet === 'incidents' && this.eleveSelectionne) {
      this.chargerIncidents();
    }
    if (onglet === 'lettres' && this.eleveSelectionne) {
      this.chargerLettres();
    }
  }

  chargerIncidents(): void {
    if (!this.eleveSelectionne) return;
    this.chargementIncidents = true;
    this.incidentDisciplineService.findByEleve(this.eleveSelectionne.id).subscribe({
      next: (incidents) => {
        this.incidents = incidents;
        this.chargementIncidents = false;
      },
      error: () => {
        this.chargementIncidents = false;
      },
    });
  }

  ajouterIncident(): void {
    if (!this.eleveSelectionne || !this.periodeId || !this.nouveauMotifIncident.trim()) return;
    this.enregistrementIncidentEnCours = true;
    this.incidentDisciplineService
      .enregistrer({
        eleveId: this.eleveSelectionne.id,
        periodeId: this.periodeId,
        date: this.nouvelleDateIncident,
        motif: this.nouveauMotifIncident.trim(),
      })
      .subscribe({
        next: () => {
          this.enregistrementIncidentEnCours = false;
          this.nouveauMotifIncident = '';
          this.chargerIncidents();
        },
        error: (err) => {
          this.enregistrementIncidentEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'enregistrement de l'incident a échoué." });
        },
      });
  }

  supprimerIncident(incident: IncidentDisciplineDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cet incident ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.incidentDisciplineService.delete(incident.id).subscribe({
        next: () => this.chargerIncidents(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  initiales(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.rechercheEnCours = true;
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => {
        this.resultatsEleves = page.content;
        this.rechercheEnCours = false;
      },
      error: () => (this.rechercheEnCours = false),
    });
  }

  selectionnerEleve(eleve: EleveDto): void {
    this.eleveSelectionne = eleve;
    this.resultatsEleves = [];
    this.rechercheEleve = '';
    this.charger();
    if (this.ongletActif === 'incidents') {
      this.chargerIncidents();
    }
    if (this.ongletActif === 'lettres') {
      this.chargerLettres();
    }
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
    this.absences = [];
    this.incidents = [];
    this.alerte = null;
    this.lettres = [];
  }

  charger(): void {
    if (!this.eleveSelectionne) return;
    this.chargement = true;
    this.erreur = '';
    this.absenceService.findByEleve(this.eleveSelectionne.id, this.debut, this.fin, { size: 100 }).subscribe({
      next: (page) => {
        this.absences = page.content;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les absences.';
        this.chargement = false;
      },
    });
    this.chargerAlerte();
  }

  /** Compare les absences/retards non justifiés de l'élève sur la période aux seuils d'alerte paramétrés - cf. ABS-05. */
  chargerAlerte(): void {
    if (!this.eleveSelectionne) return;
    this.absenceService.evaluerAlerte(this.eleveSelectionne.id, this.debut, this.fin).subscribe({
      next: (alerte) => (this.alerte = alerte),
      error: () => (this.alerte = null),
    });
  }

  libelleTypeMotif(type: TypeMotifAbsence | null): string {
    return type ? MOTIFS_ABSENCE[type] : '';
  }

  justifier(absence: AbsenceDto): void {
    Swal.fire({
      title: "Justifier l'absence",
      html:
        '<select id="swal-type-motif" class="swal2-select">' +
        Object.entries(MOTIFS_ABSENCE).map(([cle, libelle]) => `<option value="${cle}">${libelle}</option>`).join('') +
        '</select>' +
        '<input id="swal-motif" class="swal2-input" placeholder="Détail (facultatif)">',
      showCancelButton: true,
      confirmButtonText: 'Justifier',
      cancelButtonText: 'Annuler',
      preConfirm: () => ({
        typeMotif: (document.getElementById('swal-type-motif') as HTMLSelectElement).value as TypeMotifAbsence,
        motif: (document.getElementById('swal-motif') as HTMLInputElement).value,
      }),
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      this.justificationEnCours = absence.id;
      this.absenceService.justifier(absence.id, result.value.typeMotif, result.value.motif || undefined).subscribe({
        next: () => {
          this.justificationEnCours = null;
          this.charger();
        },
        error: (err) => {
          this.justificationEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La justification a échoué.' });
        },
      });
    });
  }

  declencherChoixFichier(absence: AbsenceDto, inputFichier: HTMLInputElement): void {
    this.absenceCiblee = absence;
    inputFichier.click();
  }

  onFichierJustificatifSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0];
    input.value = '';
    if (!fichier || !this.absenceCiblee) return;
    const absence = this.absenceCiblee;
    this.absenceCiblee = null;
    this.uploadJustificatifEnCours = absence.id;
    this.absenceService.ajouterJustificatif(absence.id, fichier).subscribe({
      next: () => {
        this.uploadJustificatifEnCours = null;
        this.charger();
      },
      error: (err) => {
        this.uploadJustificatifEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Échec de l'envoi du justificatif." });
      },
    });
  }

  voirJustificatif(absence: AbsenceDto): void {
    this.absenceService.previsualiserJustificatif(absence.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        Swal.fire({
          title: absence.nomFichierJustificatif || 'Justificatif',
          html: `<iframe src="${url}" style="width:100%;height:65vh;border:0"></iframe>`,
          width: 640,
          showCancelButton: true,
          confirmButtonText: 'Télécharger',
          cancelButtonText: 'Fermer',
          didClose: () => window.URL.revokeObjectURL(url),
        }).then((result) => {
          if (!result.isConfirmed) return;
          const lien = document.createElement('a');
          lien.href = url;
          lien.download = absence.nomFichierJustificatif || 'justificatif';
          lien.click();
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de charger le justificatif.' }),
    });
  }

  supprimer(absence: AbsenceDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cette absence ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.absenceService.delete(absence.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  chargerLettres(): void {
    if (!this.eleveSelectionne) return;
    this.chargementLettres = true;
    this.lettreAvertissementService.findByEleve(this.eleveSelectionne.id).subscribe({
      next: (lettres) => {
        this.lettres = lettres;
        this.chargementLettres = false;
      },
      error: () => (this.chargementLettres = false),
    });
  }

  /** Prépare le texte (modèle établissement + données réelles de l'élève sur la période), puis ouvre l'édition - cf. ABS-08. */
  nouvelleLettre(): void {
    if (!this.eleveSelectionne) return;
    this.lettreAvertissementService.apercu(this.eleveSelectionne.id, this.debut, this.fin).subscribe({
      next: ({ contenu }) => this.ouvrirEditionLettre(contenu),
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de préparer la lettre.' }),
    });
  }

  private ouvrirEditionLettre(contenuPreRempli: string): void {
    Swal.fire({
      title: "Lettre d'avertissement — à l'attention des parents",
      input: 'textarea',
      inputValue: contenuPreRempli,
      showCancelButton: true,
      confirmButtonText: 'Générer le PDF',
      cancelButtonText: 'Annuler',
      width: 700,
      inputValidator: (valeur) => (!valeur ? 'Le contenu est requis.' : undefined),
      didOpen: () => {
        const zone = document.querySelector('.swal2-textarea') as HTMLTextAreaElement | null;
        if (zone) zone.style.height = '320px';
      },
    }).then((result) => {
      if (!result.isConfirmed || !this.eleveSelectionne) return;
      const saisiParId = this.authService.sessionValue?.userId;
      if (!saisiParId) {
        Swal.fire({ icon: 'error', title: 'Erreur', text: 'Session expirée, veuillez vous reconnecter.' });
        return;
      }
      this.genererLettreEnCours = true;
      this.lettreAvertissementService
        .generer({ eleveId: this.eleveSelectionne.id, debut: this.debut, fin: this.fin, contenu: result.value, saisiParId })
        .subscribe({
          next: () => {
            this.genererLettreEnCours = false;
            this.chargerLettres();
          },
          error: (err) => {
            this.genererLettreEnCours = false;
            Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'Échec de la génération de la lettre.' });
          },
        });
    });
  }

  telechargerLettre(lettre: LettreAvertissementDto): void {
    this.telechargementLettreEnCours = lettre.id;
    this.lettreAvertissementService.telechargerPdf(lettre.id).subscribe({
      next: (blob) => {
        this.telechargementLettreEnCours = null;
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = 'lettre-avertissement.pdf';
        lien.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => {
        this.telechargementLettreEnCours = null;
        Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de télécharger la lettre.' });
      },
    });
  }
}

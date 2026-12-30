import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { CoursTouchesDto, EdtService, EnseignantDto, EnseignantService, FORMULAIRE, ModificationDto, SalleDto, SalleService, aujourdhui, confirmer, decalerJour as plus, executer, heure } from '@core';

/** Ce qui change un jour précis, sans toucher à l'emploi du temps de l'année. */
@Component({
  selector: 'app-edt-remplacements',
  imports: [DatePipe, FORMULAIRE],
  templateUrl: './remplacements.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class RemplacementsComponent implements OnInit {
  readonly jour = aujourdhui();
  readonly court = heure;
  mode: 'absence' | 'deplacement' = 'absence';
  enseignants: EnseignantDto[] = [];
  salles: SalleDto[] = [];
  enseignantId = '';
  debut = this.jour;
  fin = this.jour;
  motif = '';
  cours: CoursTouchesDto[] | null = null;
  creneauId = '';
  salleId = '';
  nouvelleDate = '';
  nouveauDebut = '';
  nouvelleFin = '';
  periode: 'venir' | 'passes' = 'venir';
  changements: ModificationDto[] = [];
  occupe = false;
  erreur = '';

  constructor(private service: EdtService, private enseignantsService: EnseignantService, private sallesService: SalleService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.enseignantsService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content.filter((e) => e.statut === 'ACTIF')), error: (e: Error) => (this.erreur = e.message) });
    this.sallesService.findAll().subscribe({ next: (s) => (this.salles = s), error: () => undefined });
    this.lister();
    // Depuis une absence déjà notée dans « Heures et absences » : il reste à choisir les remplaçants.
    const p = this.route.snapshot.queryParamMap, absent = p.get('absent');
    if (absent) {
      this.enseignantId = absent;
      this.debut = p.get('du') ?? this.debut;
      this.fin = p.get('au') ?? this.debut;
      this.chercher();
    }
  }

  changer(mode: 'absence' | 'deplacement'): void {
    this.mode = mode;
    this.cours = null;
  }

  chercher(): void {
    this.occupe = true;
    this.creneauId = '';
    executer(this.service.coursTouches(this.enseignantId, this.debut, this.mode === 'absence' ? this.fin : this.debut), (c) => {
      this.occupe = false;
      // Le premier de la liste est le mieux placé ; un remplaçant déjà choisi reste.
      this.cours = c.map((x) => ({ ...x, remplacantId: x.remplacantId ?? (x.candidats[0]?.competent ? x.candidats[0].enseignantId : null) }));
    }, () => (this.occupe = false));
  }

  precision(p: CoursTouchesDto['candidats'][number]): string {
    const dit = [p.competent && 'même matière', p.connaitLaClasse && 'connaît la classe', p.coursCeJour > 0 && `${p.coursCeJour} cours ce jour`].filter(Boolean);
    return dit.length ? ` (${dit.join(', ')})` : '';
  }

  noter(): void {
    const cours = (this.cours ?? []).map((c) => ({ creneauId: c.creneauId, date: c.date, remplacantId: c.remplacantId }));
    this.envoyer(this.service.noterAbsence({ enseignantId: this.enseignantId, debut: this.debut, fin: this.fin, motif: this.motif.trim() || null, cours }), 'Absence enregistrée');
  }

  reprendre(): void {
    const c = this.cours?.find((x) => x.creneauId === this.creneauId);
    if (!c) return;
    this.nouveauDebut = heure(c.debut);
    this.nouvelleFin = heure(c.fin);
    this.salleId = this.salles.find((s) => s.nom === c.salle)?.id ?? '';
  }

  deplacer(): void {
    this.envoyer(this.service.deplacer({ creneauId: this.creneauId, date: this.debut, nouvelleDate: this.nouvelleDate, debut: this.nouveauDebut, fin: this.nouvelleFin, salleId: this.salleId, motif: this.motif.trim() || null }), 'Cours déplacé');
  }

  annuler(m: ModificationDto): void {
    executer(confirmer('Annuler ce changement ?', 'Oui, le cours a lieu', 'Les personnes concernées sont prévenues que le cours a lieu normalement.').pipe(switchMap(() => this.service.annulerChangement(m.id))), () => this.lister());
  }

  lister(): void {
    const [debut, fin] = this.periode === 'venir' ? [this.jour, plus(this.jour, 60)] : [plus(this.jour, -60), plus(this.jour, -1)];
    this.service.changements(debut, fin).subscribe({ next: (c) => (this.changements = c), error: (e: Error) => (this.erreur = e.message) });
  }

  private envoyer(action: ReturnType<EdtService['noterAbsence']>, titre: string): void {
    this.occupe = true;
    executer(action, () => {
      this.occupe = false;
      this.cours = null;
      this.motif = '';
      this.lister();
      Swal.fire({ icon: 'success', title: titre, timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}

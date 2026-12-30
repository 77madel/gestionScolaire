import { Component, Input, OnInit } from '@angular/core';
import { Subject, debounceTime, distinctUntilChanged, of, switchMap } from 'rxjs';
import { FeatherModule } from 'angular-feather';
import { CANAUX_FAMILLE, CanalFamille, FORMULAIRE, LANGUES_FAMILLE, ParentConnuDto, TuteurDto, TuteurService, confirmer, executer } from '@core';

const VIDE: Partial<TuteurDto> = {
  nom: '', prenom: '', lienParente: '', telephone: '', numeroWhatsapp: null, email: null, adresse: null, canalPrefere: 'SMS', langue: 'Français',
  tuteurPrincipal: false, recoitBulletin: true, recoitAlertes: true, responsablePaiement: false, personneId: null,
};

/**
 * Responsables d'un élève. Un parent déjà connu de l'école se retrouve par son nom ou son téléphone et garde une seule fiche.
 * Sans eleveId (élève pas encore créé), les saisies restent dans `enAttente` et s'enregistrent avec la fiche.
 */
@Component({
  selector: 'app-responsables',
  imports: [FORMULAIRE, FeatherModule],
  templateUrl: './responsables.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class ResponsablesComponent implements OnInit {
  @Input() eleveId: string | null = null;

  liste: Partial<TuteurDto>[] = [];
  saisie: Partial<TuteurDto> | null = null;
  recherche = '';
  connus: ParentConnuDto[] = [];
  enCours = false;
  readonly canaux = Object.entries(CANAUX_FAMILLE) as [CanalFamille, string][];
  readonly langues = LANGUES_FAMILLE;
  readonly liens = ['Père', 'Mère', 'Oncle', 'Tante', 'Grand-père', 'Grand-mère', 'Frère', 'Sœur', 'Tuteur légal'];
  private indice = -1;
  private readonly frappe = new Subject<string>();

  constructor(private service: TuteurService) {
    this.frappe
      .pipe(debounceTime(300), distinctUntilChanged(), switchMap((q) => (q.trim().length < 2 ? of([]) : this.service.connus(q.trim()))))
      .subscribe((p) => (this.connus = p));
  }

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    if (this.eleveId) this.service.findByEleve(this.eleveId).subscribe((r) => (this.liste = r));
  }

  chercher(): void {
    this.frappe.next(this.recherche);
  }

  ajouter(connu?: ParentConnuDto): void {
    this.indice = -1;
    const premier = !this.liste.some((t) => t.tuteurPrincipal);
    this.saisie = { ...VIDE, tuteurPrincipal: premier, responsablePaiement: premier };
    if (connu) {
      const { id, enfants, ...coordonnees } = connu;
      Object.assign(this.saisie, coordonnees, { personneId: id, autresEnfants: enfants });
    }
    this.connus = [];
    this.recherche = '';
  }

  modifier(t: Partial<TuteurDto>, indice: number): void {
    this.indice = indice;
    this.saisie = { ...VIDE, ...t };
  }

  enregistrer(): void {
    const t = this.saisie;
    if (!t) return;
    const propre = { ...t, email: t.email?.trim() || null, adresse: t.adresse?.trim() || null, numeroWhatsapp: t.numeroWhatsapp?.trim() || null };
    if (!this.eleveId) {
      if (propre.tuteurPrincipal) this.liste.forEach((a) => (a.tuteurPrincipal = false));
      if (this.indice < 0) this.liste.push(propre);
      else this.liste[this.indice] = propre;
      this.saisie = null;
      return;
    }
    this.enCours = true;
    executer(
      t.id ? this.service.update(t.id, { ...propre, eleveId: this.eleveId }) : this.service.create({ ...propre, eleveId: this.eleveId }),
      () => {
        this.enCours = false;
        this.saisie = null;
        this.charger();
      },
      () => (this.enCours = false)
    );
  }

  retirer(t: Partial<TuteurDto>, indice: number): void {
    confirmer(`Retirer ${t.prenom} ${t.nom} ?`, 'Retirer', t.autresEnfants?.length ? 'Sa fiche reste pour ses autres enfants.' : '').subscribe(() => {
      if (t.id) executer(this.service.delete(t.id), () => this.charger());
      else this.liste.splice(indice, 1);
      this.saisie = null;
    });
  }

  droits(t: Partial<TuteurDto>): string {
    return [t.recoitBulletin && 'bulletins', t.recoitAlertes && 'alertes', t.responsablePaiement && 'paiement'].filter(Boolean).join(', ') || 'aucun';
  }
}

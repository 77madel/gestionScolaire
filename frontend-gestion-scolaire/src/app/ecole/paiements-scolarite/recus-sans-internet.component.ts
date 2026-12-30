import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { from, filter, map, switchMap } from 'rxjs';
import { AuthService, CaisseHorsLigneService, PreparationCaisseDto, RecuGarde, RecuSansInternetDto, Role, SuiviCaisseDto, confirmer, demanderTexte, executer } from '@core';
import Swal from 'sweetalert2';
import { imprimerRecu } from './recu-provisoire';

/** Reçus donnés sans internet : ceux de cet appareil pas encore partis, et ceux qui ne correspondent pas au compte de l'élève. */
@Component({
  selector: 'app-recus-sans-internet',
  imports: [DatePipe, DecimalPipe],
  styleUrls: ['../_ui-ecole.scss'],
  template: `
    @if (gardes.length) {
      <div class="carte-arrondie mb-3">
        <h6>Reçus donnés sans internet, pas encore envoyés</h6>
        <p class="text-muted">{{ total | number }} FCFA en espèces. L'envoi se fera dès que la connexion revient : ne videz pas la mémoire du navigateur avant.</p>
        @for (r of gardes; track r.id) {
          <div class="d-flex flex-wrap align-items-center gap-2 py-2 border-top">
            <span class="me-auto"><strong>{{ r.numeroRecu }}</strong>, {{ r.envoi.eleveNom }}, {{ r.envoi.montant | number }} FCFA, {{ r.saisiLe | date: 'dd/MM à HH:mm' }}
              @if (r.refus) { <span class="text-danger d-block">{{ r.refus }}</span> }</span>
            @if (r.refus) { <button type="button" class="btn-pill btn-pill--plein" (click)="caisse.reessayer(r)">Réessayer</button> }
            <button type="button" class="btn-pill btn-pill--contour" (click)="imprimer(r)">Imprimer</button>
          </div>
        }
      </div>
    }
    @if (suivi?.aVerifier?.length) {
      <div class="carte-arrondie mb-3">
        <h6>Reçus donnés sans internet, à vérifier</h6>
        <p class="text-muted">La famille a payé et tient son reçu, mais il ne correspond pas au compte de l'élève.</p>
        @for (r of suivi?.aVerifier; track r.id) {
          <div class="d-flex flex-wrap align-items-center gap-2 py-2 border-top">
            <span class="me-auto"><strong>{{ r.numeroRecu }}</strong>, {{ r.eleve }}, {{ r.montant | number }} FCFA, donné par {{ r.saisiPar }} le {{ r.saisiLe | date: 'dd/MM à HH:mm' }}
              <span class="text-danger d-block">{{ r.motif }}</span></span>
            <button type="button" class="btn-pill btn-pill--plein" (click)="reprendre(r)">Réessayer</button>
            <button type="button" class="btn-pill btn-pill--contour" (click)="corriger(r)">Enregistrer moins</button>
            @if (direction && r.saisiParId !== moi) { <button type="button" class="btn-pill btn-pill--contour" (click)="annuler(r)">Annuler le reçu</button> }
          </div>
        }
      </div>
    }
    @for (p of suivi?.postes; track p.id) {
      @if (p.manquants.length) {
        <div class="alert alert-warning">Série {{ p.serie }} ({{ p.nom }}) : {{ p.manquants.length > 1 ? 'les reçus' : 'le reçu' }} {{ p.manquants.join(', ') }} {{ p.manquants.length > 1 ? 'ne sont pas arrivés' : "n'est pas arrivé" }}.
          Vérifiez que cet appareil s'est bien reconnecté.</div>
      }
    }`,
})
export class RecusSansInternetComponent implements OnInit {
  gardes: RecuGarde[] = [];
  suivi: SuiviCaisseDto | null = null;
  readonly direction: boolean;
  readonly moi: string | undefined;
  private readonly fin = inject(DestroyRef);

  constructor(readonly caisse: CaisseHorsLigneService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
    this.moi = auth.sessionValue?.userId;
  }

  ngOnInit(): void {
    this.caisse.change$.pipe(takeUntilDestroyed(this.fin)).subscribe(() => this.charger());
    this.charger();
    this.caisse.envoyer();
  }

  get total(): number {
    return this.gardes.reduce((s, r) => s + r.envoi.montant, 0);
  }

  private charger(): void {
    this.gardes = this.caisse.enAttente;
    if (navigator.onLine) this.caisse.suivi().subscribe({ next: (s) => (this.suivi = s), error: () => undefined });
  }

  imprimer(r: RecuGarde): void {
    imprimerRecu(r, this.caisse.preparation as PreparationCaisseDto);
  }

  reprendre(r: RecuSansInternetDto): void {
    executer(this.caisse.reprendre(r.id, null), () => this.charger());
  }

  /** La famille a trop versé : on enregistre ce qui est dû, et on lui rend le reste. */
  corriger(r: RecuSansInternetDto): void {
    executer(
      from(Swal.fire({
        title: `Reçu ${r.numeroRecu}`, text: `La famille a versé ${r.montant.toLocaleString('fr-FR')} FCFA. Quelle somme enregistrer ? Le reste est à lui rendre.`, input: 'number',
        inputAttributes: { min: '1', max: String(r.montant - 1), step: '1' }, showCancelButton: true, confirmButtonText: 'Enregistrer', cancelButtonText: 'Annuler',
        inputValidator: (v) => (Number.isInteger(+v) && +v > 0 && +v < r.montant ? null : 'Écrivez une somme plus petite que celle versée.'),
      })).pipe(filter((x) => x.isConfirmed), map((x) => +x.value), switchMap((montant) => this.caisse.reprendre(r.id, montant))),
      (fait) => { this.charger(); Swal.fire({ icon: 'success', title: 'Paiement enregistré', text: fait.motif ?? '' }); }
    );
  }

  annuler(r: RecuSansInternetDto): void {
    executer(
      confirmer(`Annuler le reçu ${r.numeroRecu} ?`, 'Continuer', `${r.montant.toLocaleString('fr-FR')} FCFA doivent être rendus à la famille.`).pipe(
        switchMap(() => demanderTexte('Pourquoi ?', 'Annuler le reçu', 300, 'Motif')), switchMap((motif) => this.caisse.annuler(r.id, motif))),
      () => this.charger()
    );
  }
}

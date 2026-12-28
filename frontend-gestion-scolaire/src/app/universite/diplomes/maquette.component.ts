import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { executer } from '../confirmation';
import { MaquetteDto, ModeleDto, ZoneDto } from './diplomes.model';
import { DiplomesService } from './diplomes.service';
import { FAMILLES, aimanter, changerFond, contenir, nouvelleZone, placerSignatures, remplirExemple, zonesDeDepart } from './maquette.model';

/** Import du dessin de l'université, et placement des textes dessus (EF-DIP-02). */
@Component({
  selector: 'app-maquette-document',
  imports: [FormsModule],
  templateUrl: './maquette.component.html',
  styleUrls: ['../universite.scss', './maquette.component.scss'],
})
export class MaquetteComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) modele!: ModeleDto;
  @Input() maquette: MaquetteDto | null = null;
  /** Images des signatures du premier et du second signataire. */
  @Input() signatures: string[] = ['', ''];
  @Input() mots: string[] = [];
  @Input() modifiable = false;
  @Output() maquetteChange = new EventEmitter<MaquetteDto>();

  choisie: ZoneDto | null = null;
  image = '';
  envoi = false;
  /** Le trait du milieu, montré pendant un déplacement. */
  auMilieu = false;
  readonly familles = FAMILLES;
  readonly exemple = remplirExemple;
  private fondAffiche = '';
  private geste: { zone: ZoneDto; px: number; py: number; x: number; y: number; largeur: number; agrandir: boolean; feuille: DOMRect } | null = null;
  private readonly mesure = document.createElement('canvas').getContext('2d');

  constructor(private api: DiplomesService) {}

  ngOnChanges(): void {
    if (!this.maquette?.zones.includes(this.choisie as ZoneDto)) this.choisie = null;
    const fond = this.maquette?.fondId ?? '';
    if (fond === this.fondAffiche) return;
    this.fondAffiche = fond;
    this.oublierImage();
    if (!fond) return;
    this.api.imageFond(fond).subscribe((blob) => {
      if (this.fondAffiche === fond) this.image = URL.createObjectURL(blob);
    });
  }

  ngOnDestroy(): void {
    this.fondAffiche = '';
    this.oublierImage();
  }

  private oublierImage(): void {
    if (this.image) URL.revokeObjectURL(this.image);
    this.image = '';
  }

  importer(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier || this.envoi) return;
    this.envoi = true;
    const type = this.modele.type;
    executer(this.api.deposerFond(fichier), (fond) => {
      this.envoi = false;
      if (this.modele.type !== type) return;
      const maquette = this.maquette ? changerFond(this.maquette, fond) : { fondId: fond.id, fond, imprimerFond: true, zones: zonesDeDepart(type, fond) };
      placerSignatures(maquette, [this.modele.signatureId, this.modele.secondeSignatureId]);
      this.maquetteChange.emit(maquette);
    }, () => (this.envoi = false));
  }

  // --- Textes ---

  ajouter(): void {
    const m = this.maquette;
    if (!m?.fond) return;
    this.choisie = nouvelleZone('Nouveau texte', m.fond.largeur * 0.25, m.fond.hauteur * 0.05, m.fond.largeur * 0.5);
    m.zones.push(this.choisie);
  }

  retirer(zone: ZoneDto): void {
    if (!this.maquette) return;
    this.maquette.zones = this.maquette.zones.filter((z) => z !== zone);
    this.choisie = null;
  }

  inserer(champ: HTMLTextAreaElement, mot: string): void {
    const z = this.choisie;
    if (!z) return;
    const debut = champ.selectionStart ?? z.texte.length;
    z.texte = `${z.texte.slice(0, debut)}{${mot}}${z.texte.slice(champ.selectionEnd ?? debut)}`;
    champ.focus();
  }

  centrer(z: ZoneDto): void {
    if (this.maquette?.fond) this.placer(z, { x: (this.maquette.fond.largeur - z.largeur) / 2 });
  }

  placer(z: ZoneDto, places: Partial<ZoneDto>): void {
    if (this.maquette?.fond) Object.assign(z, contenir({ ...z, ...places }, this.maquette.fond));
  }

  // --- Souris, doigt et clavier ---

  saisir(e: PointerEvent, zone: ZoneDto, feuille: HTMLElement, agrandir = false): void {
    e.stopPropagation();
    this.choisie = zone;
    if (!this.modifiable || e.button !== 0) return;
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    this.geste = { zone, px: e.clientX, py: e.clientY, x: zone.x, y: zone.y, largeur: zone.largeur, agrandir, feuille: feuille.getBoundingClientRect() };
  }

  glisser(e: PointerEvent): void {
    const g = this.geste;
    const fond = this.maquette?.fond;
    if (!g || !fond) return;
    e.stopPropagation();
    const mm = fond.largeur / g.feuille.width;
    const dx = (e.clientX - g.px) * mm;
    const dy = (e.clientY - g.py) * mm;
    if (g.agrandir) {
      this.placer(g.zone, { largeur: Math.min(g.largeur + dx, fond.largeur - g.x) });
    } else {
      const x = aimanter(g.x + dx, g.largeur, fond.largeur);
      this.placer(g.zone, { x, y: g.y + dy });
      this.auMilieu = x === (fond.largeur - g.largeur) / 2;
    }
  }

  lacher(): void {
    this.geste = null;
    this.auMilieu = false;
  }

  touche(e: KeyboardEvent, z: ZoneDto): void {
    const sens: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };
    const s = sens[e.key];
    if (!s || !this.modifiable) return;
    e.preventDefault();
    const pas = e.shiftKey ? 5 : 0.5;
    this.placer(z, { x: z.x + s[0] * pas, y: z.y + s[1] * pas });
  }

  /** Entrée applique le nombre saisi, sans valider tout le modèle. */
  valider(e: Event): void {
    if (!(e.target instanceof HTMLInputElement)) return;
    e.preventDefault();
    e.target.blur();
  }

  // --- Affichage ---

  /** Taille à l'écran, en part de la largeur de la feuille. Un texte tenu sur une ligne rétrécit comme sur le PDF. */
  corps(z: ZoneDto): number {
    const largeur = this.maquette?.fond?.largeur ?? 210;
    let taille = z.taille;
    if (z.uneLigne && this.mesure) {
      this.mesure.font = `${z.italique ? 'italic ' : ''}${z.gras ? 'bold ' : ''}100px ${FAMILLES[z.police]}`;
      const place = Math.max(...remplirExemple(z.texte).split('\n').map((l) => this.mesure!.measureText(l).width)) * (z.taille / 100) * (25.4 / 72);
      if (place > z.largeur) taille *= z.largeur / place;
    }
    return ((taille * 25.4) / 72 / largeur) * 100;
  }
}

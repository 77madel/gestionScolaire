import { Component, HostListener, Injector, OnDestroy, OnInit, afterNextRender } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EmplacementImageVitrine, VitrinePubliqueDto, VitrinePubliqueService } from '@core';

/**
 * Page publique (sans authentification) du site vitrine d'un établissement - cf.
 * VitrinePubliqueController côté backend. Accessible via /vitrine/:etablissementId (nom de
 * l'établissement en minuscules avec tirets, ou son identifiant), en dehors de
 * MainLayoutComponent/AuthGuard (cf. app.routes.ts).
 */
@Component({
  selector: 'app-vitrine-publique',
  standalone: true,
  imports: [CommonModule, FeatherModule],
  templateUrl: './vitrine-publique.component.html',
  styleUrl: './vitrine-publique.component.scss',
})
export class VitrinePubliqueComponent implements OnInit, OnDestroy {
  /** Couleurs utilisées quand l'établissement n'en a pas choisi (mêmes valeurs que l'écran de gestion). */
  private static readonly COULEUR_PRIMAIRE_DEFAUT = '#1b3f8b';
  private static readonly COULEUR_ACCENT_DEFAUT = '#ff7a00';

  vitrine: VitrinePubliqueDto | null = null;
  chargement = true;
  introuvable = false;
  enteteAuScroll = false;
  boutonHautVisible = false;
  menuOuvert = false;
  temoignageActif = 0;
  anneeCourante = new Date().getFullYear();

  /** Révèle les sections/compte les chiffres clés à l'apparition dans le viewport - cf. initAnimations(). */
  private observateur: IntersectionObserver | null = null;
  private minuterieTemoignages: ReturnType<typeof setInterval> | null = null;
  private minuterieDiaporama: ReturnType<typeof setInterval> | null = null;
  diapoActive = 0;

  constructor(
    private route: ActivatedRoute,
    private vitrinePubliqueService: VitrinePubliqueService,
    private injector: Injector,
  ) {}

  ngOnInit(): void {
    const identifiant = this.route.snapshot.paramMap.get('etablissementId');
    if (!identifiant) {
      this.introuvable = true;
      this.chargement = false;
      return;
    }

    this.vitrinePubliqueService.obtenir(identifiant).subscribe({
      next: (v) => {
        // Listes absentes si le backend n'est pas encore à jour (avant V44) : on évite tout plantage.
        this.vitrine = { ...v, formations: v.formations ?? [], atouts: v.atouts ?? [], photosAccueil: v.photosAccueil ?? [] };
        this.chargement = false;
        document.title = v.nom;
        // Le contenu (*ngIf) n'est dans le DOM qu'après le prochain rendu : un setTimeout ne
        // suffit pas (il peut passer avant), on attend explicitement ce rendu.
        afterNextRender(() => this.initAnimations(), { injector: this.injector });
        this.demarrerDefilementTemoignages();
        this.demarrerDiaporama();
      },
      error: () => {
        this.introuvable = true;
        this.chargement = false;
      },
    });
  }

  ngOnDestroy(): void {
    this.observateur?.disconnect();
    if (this.minuterieTemoignages) clearInterval(this.minuterieTemoignages);
    if (this.minuterieDiaporama) clearInterval(this.minuterieDiaporama);
  }

  @HostListener('window:scroll')
  onScroll(): void {
    this.enteteAuScroll = window.scrollY > 40;
    this.boutonHautVisible = window.scrollY > 600;
  }

  // --- Thème ---

  /** Variables CSS appliquées à la racine de la page : tout le style en découle (cf. .scss). */
  get styleTheme(): Record<string, string> {
    const primaire = this.vitrine?.couleurPrimaire || VitrinePubliqueComponent.COULEUR_PRIMAIRE_DEFAUT;
    const accent = this.vitrine?.couleurAccent || VitrinePubliqueComponent.COULEUR_ACCENT_DEFAUT;
    return { '--vp-primaire': primaire, '--vp-accent': accent };
  }

  // --- Images ---

  get urlLogo(): string {
    return this.vitrine ? this.vitrinePubliqueService.urlLogo(this.vitrine.etablissementId) : '';
  }

  urlImage(emplacement: EmplacementImageVitrine, chemin: string | null): string | null {
    return this.vitrine && chemin ? this.vitrinePubliqueService.urlImage(this.vitrine.etablissementId, emplacement, chemin) : null;
  }

  urlPhotoMembreEquipe(id: string): string {
    return this.vitrinePubliqueService.urlPhotoMembreEquipe(id);
  }

  urlPhotoTemoignage(id: string): string {
    return this.vitrinePubliqueService.urlPhotoTemoignage(id);
  }

  urlLogoPartenaire(id: string): string {
    return this.vitrinePubliqueService.urlLogoPartenaire(id);
  }

  // --- Contenu dérivé ---

  get aDesFormations(): boolean {
    const v = this.vitrine;
    return !!v && (v.formations.length > 0 || v.niveaux.length > 0 || v.filieres.length > 0);
  }

  /** Sans formation saisie, on retombe sur les niveaux puis les filières de la scolarité. */
  get formationsAffichees(): { titre: string; description: string | null }[] {
    const v = this.vitrine;
    if (!v) return [];
    if (v.formations.length) return v.formations;
    return [...v.niveaux, ...v.filieres].map((titre) => ({ titre, description: null }));
  }

  get aDesReseaux(): boolean {
    const v = this.vitrine;
    return !!v && !!(v.facebook || v.linkedin || v.x || v.instagram || v.whatsapp);
  }

  /** wa.me n'accepte que des chiffres (indicatif compris, sans "+", espaces ni tirets). */
  get lienWhatsapp(): string | null {
    const chiffres = this.vitrine?.whatsapp?.replace(/\D/g, '');
    return chiffres ? `https://wa.me/${chiffres}` : null;
  }

  /** Partenaires dupliqués : le défilement continu boucle sans saut visible (cf. .vp-defilement). */
  get partenairesDefilement() {
    const p = this.vitrine?.partenaires ?? [];
    return p.length > 3 ? [...p, ...p] : p;
  }

  // --- Interactions ---

  scrollVers(id: string): void {
    this.menuOuvert = false;
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' });
  }

  remonter(): void {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  choisirTemoignage(index: number): void {
    this.temoignageActif = index;
    // Un choix manuel relance le délai, pour ne pas changer de témoignage pendant la lecture.
    this.demarrerDefilementTemoignages();
  }

  initiales(nom: string): string {
    return nom
      .split(' ')
      .filter(Boolean)
      .slice(0, 2)
      .map((mot) => mot[0]?.toUpperCase())
      .join('');
  }

  // --- Diaporama d'accueil ---

  /** URLs des photos du bandeau d'accueil (ancienne photo unique en secours si le diaporama est vide). */
  get diapositives(): string[] {
    const v = this.vitrine;
    if (!v) return [];
    if (v.photosAccueil.length) return v.photosAccueil.map((p) => this.vitrinePubliqueService.urlPhotoAccueil(p));
    const unique = this.urlImage('hero', v.imageHero);
    return unique ? [unique] : [];
  }

  allerDiapo(index: number): void {
    const total = this.diapositives.length;
    if (!total) return;
    this.diapoActive = (index + total) % total;
    // Un clic relance le délai, pour ne pas enchaîner aussitôt sur la suivante.
    this.demarrerDiaporama();
  }

  private demarrerDiaporama(): void {
    if (this.minuterieDiaporama) clearInterval(this.minuterieDiaporama);
    if (this.diapositives.length < 2) return;
    this.minuterieDiaporama = setInterval(() => {
      this.diapoActive = (this.diapoActive + 1) % this.diapositives.length;
    }, 6000);
  }

  private demarrerDefilementTemoignages(): void {
    if (this.minuterieTemoignages) clearInterval(this.minuterieTemoignages);
    const total = this.vitrine?.temoignages.length ?? 0;
    if (total < 2) return;
    this.minuterieTemoignages = setInterval(() => {
      this.temoignageActif = (this.temoignageActif + 1) % total;
    }, 7000);
  }

  private initAnimations(tentative = 0): void {
    const elements = document.querySelectorAll<HTMLElement>('.vp-reveal, .vp-chiffre__valeur');
    // Le contenu *ngIf peut ne pas être encore dans le DOM : on réessaie brièvement.
    if (!elements.length && tentative < 20) {
      setTimeout(() => this.initAnimations(tentative + 1), 50);
      return;
    }

    if (typeof IntersectionObserver === 'undefined') {
      // Navigateur trop ancien : on affiche tout directement plutôt que de laisser du contenu caché.
      elements.forEach((e) => this.reveler(e));
      return;
    }

    // Ce qui est déjà à l'écran (le hero) s'affiche tout de suite, sans dépendre de l'observateur.
    const hauteur = window.innerHeight;
    elements.forEach((e) => {
      const r = e.getBoundingClientRect();
      if (r.top < hauteur && r.bottom > 0) this.reveler(e);
    });

    this.observateur = new IntersectionObserver(
      (entrees) => {
        for (const entree of entrees) {
          if (entree.isIntersecting) this.reveler(entree.target as HTMLElement);
        }
      },
      { threshold: 0.15 },
    );

    elements.forEach((e) => {
      if (!e.dataset['revele']) this.observateur?.observe(e);
    });
  }

  /** Affiche un élément (et lance le compteur s'il s'agit d'un chiffre clé) - une seule fois. */
  private reveler(element: HTMLElement): void {
    if (element.dataset['revele']) return;
    element.dataset['revele'] = '1';
    element.classList.add('vp-reveal--visible');
    if (element.classList.contains('vp-chiffre__valeur')) this.animerChiffre(element);
    this.observateur?.unobserve(element);
  }

  private animerChiffre(element: HTMLElement): void {
    const cible = Number(element.dataset['valeur'] ?? '0');
    const prefixe = element.dataset['prefixe'] ?? '';
    const suffixe = element.dataset['suffixe'] ?? '';
    const duree = 1400;
    const debut = performance.now();

    const etape = (maintenant: number): void => {
      const progression = Math.min((maintenant - debut) / duree, 1);
      const accelere = 1 - Math.pow(1 - progression, 3);
      element.textContent = `${prefixe}${Math.round(cible * accelere)}${suffixe}`;
      if (progression < 1) {
        requestAnimationFrame(etape);
      }
    };

    requestAnimationFrame(etape);
  }
}

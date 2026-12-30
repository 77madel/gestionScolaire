import {
  Router,
  NavigationEnd,
  RouterLink,
  RouterLinkActive,
} from '@angular/router';
import { NgClass } from '@angular/common';
import {
  Component,
  Inject,
  ElementRef,
  OnInit,
  Renderer2,
  HostListener,
  OnDestroy,
  DOCUMENT
} from '@angular/core';
import { RouteInfo } from './sidebar.metadata';
import { TranslateModule } from '@ngx-translate/core';
import { FeatherModule } from 'angular-feather';
import { NgScrollbar } from 'ngx-scrollbar';
import { AuthService, DroitsEcoleService, MonCompteService, ProfilService, Role } from '@core';
import { Subscription, forkJoin, switchMap } from 'rxjs';
import { SidebarService } from './sidebar.service';
import { MENU_ENSEIGNANT_UNIVERSITE, MENU_BIBLIOTHECAIRE, MENU_ETUDIANT, MENU_GARANT, menuUniversite } from '../../universite/menu-universite';
import { DroitsService } from '../../universite/droits/droits.service';

/** Menu réduit pour le rôle plateforme SUPER_ADMIN : établissements et sauvegardes de la base partagée. */
const MENU_SUPER_ADMIN: RouteInfo[] = [
  {
    path: '/plateforme/dashboard',
    title: 'Tableau de bord',
    iconType: 'feather',
    icon: 'bar-chart-2',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/plateforme/etablissements',
    title: 'Établissements',
    iconType: 'feather',
    icon: 'briefcase',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/plateforme/universites',
    title: 'Universités',
    iconType: 'feather',
    icon: 'book-open',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/sauvegardes',
    title: 'Sauvegardes',
    iconType: 'feather',
    icon: 'database',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/plateforme/audit',
    title: 'Audit',
    iconType: 'feather',
    icon: 'activity',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/guide',
    title: 'Guide',
    iconType: 'feather',
    icon: 'help-circle',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
];

/** Entrée de menu "Guide" commune à tous les rôles - cf. GuideComponent. */
const MENU_GUIDE: RouteInfo = {
  path: '/guide',
  title: 'Guide',
  iconType: 'feather',
  icon: 'help-circle',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** Menu réduit pour les comptes ÉLÈVE/PARENT : aucun écran d'administration, uniquement leur espace de consultation - cf. COM-03. */
const MENU_ELEVE_PARENT: RouteInfo[] = [
  {
    path: '/espace-eleve/dossier',
    title: 'Dossier',
    iconType: 'feather',
    icon: 'user',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-eleve/emploi-du-temps',
    title: 'Emploi du temps',
    iconType: 'feather',
    icon: 'clock',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-eleve/absences',
    title: 'Absences',
    iconType: 'feather',
    icon: 'calendar',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-eleve/vie-scolaire',
    title: 'Vie scolaire',
    iconType: 'feather',
    icon: 'book',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/signalements',
    title: 'Signalements',
    iconType: 'feather',
    icon: 'alert-circle',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-eleve/bulletins',
    title: 'Bulletins',
    iconType: 'feather',
    icon: 'file-text',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-eleve/examens',
    title: 'Examens',
    iconType: 'feather',
    icon: 'award',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
];

/** Certificats et attestations délivrés par l'école. */
const MENU_DOCUMENTS_FAMILLE: RouteInfo = {
  path: '/espace-eleve/documents',
  title: 'Documents',
  iconType: 'feather',
  icon: 'file',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** Ce que l'école écrit au parent, et ses rendez-vous. */
const MENU_MESSAGES_PARENT: RouteInfo = {
  path: '/espace-eleve/messages',
  title: 'Messages',
  iconType: 'feather',
  icon: 'message-square',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

const MENU_RENDEZ_VOUS_PARENT: RouteInfo = {
  path: '/espace-eleve/rendez-vous',
  title: 'Rendez-vous',
  iconType: 'feather',
  icon: 'users',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** Les frais ne se montrent qu'aux parents, jamais à l'élève. */
const MENU_FRAIS_PARENT: RouteInfo = {
  path: '/espace-eleve/frais',
  title: 'Frais de scolarité',
  iconType: 'feather',
  icon: 'credit-card',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** "Mes cours" (espace e-learning) est réservé au rôle ÉLÈVE, pas au compte PARENT. */
const MENU_MES_COURS: RouteInfo = {
  path: '/espace-eleve/cours',
  title: 'Mes cours',
  iconType: 'feather',
  icon: 'book-open',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** "Devoirs" (dépôt de réponse) est réservé au rôle ÉLÈVE, pas au compte PARENT. */
const MENU_DEVOIRS_ELEVE: RouteInfo = {
  path: '/espace-eleve/devoirs',
  title: 'Devoirs',
  iconType: 'feather',
  icon: 'edit-3',
  class: '',
  groupTitle: false,
  badge: '',
  badgeClass: '',
  submenu: [],
};

/** Menu réduit pour les comptes ENSEIGNANT : uniquement les écrans utiles à leur activité de classe. */
const MENU_ENSEIGNANT: RouteInfo[] = [
  {
    path: '/espace-enseignant/tableau-de-bord',
    title: 'Tableau de bord',
    iconType: 'feather',
    icon: 'home',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-enseignant/emploi-du-temps',
    title: 'Emploi du temps',
    iconType: 'feather',
    icon: 'clock',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/appel',
    title: 'Appel',
    iconType: 'feather',
    icon: 'check-square',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/evaluations',
    title: 'Évaluations',
    iconType: 'feather',
    icon: 'edit-3',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/notes',
    title: 'Saisie des notes',
    iconType: 'feather',
    icon: 'check-square',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-enseignant/mes-cours',
    title: 'Mes cours',
    iconType: 'feather',
    icon: 'folder',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/espace-enseignant/devoirs',
    title: 'Devoirs',
    iconType: 'feather',
    icon: 'edit-3',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/mes-examens',
    title: 'Mes examens',
    iconType: 'feather',
    icon: 'award',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/mes-resultats',
    title: 'Résultats de mes classes',
    iconType: 'feather',
    icon: 'bar-chart-2',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/mon-cahier',
    title: 'Cahier de textes',
    iconType: 'feather',
    icon: 'book',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/comportement',
    title: 'Incidents et félicitations',
    iconType: 'feather',
    icon: 'flag',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/ecole/mon-dossier',
    title: 'Mes heures et absences',
    iconType: 'feather',
    icon: 'clock',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
  {
    path: '/signalements',
    title: 'Signalements',
    iconType: 'feather',
    icon: 'alert-circle',
    class: '',
    groupTitle: false,
    badge: '',
    badgeClass: '',
    submenu: [],
  },
];
@Component({
  selector: 'app-sidebar',
  templateUrl: './sidebar.component.html',
  styleUrls: ['./sidebar.component.sass'],
  imports: [
    RouterLink,
    NgScrollbar,
    RouterLinkActive,
    NgClass,
    FeatherModule,
    TranslateModule,
  ],
})
export class SidebarComponent implements OnInit, OnDestroy {
  public sidebarItems: RouteInfo[] = [];
  public innerHeight?: number;
  public bodyTag!: HTMLElement;
  listMaxHeight?: string;
  listMaxWidth?: string;
  userFullName?: string;
  userImg?: string;
  private role?: Role;
  headerHeight = 60;
  currentRoute?: string;
  routerObj;
  private droitsLus?: Subscription;

  constructor(
    @Inject(DOCUMENT) private document: Document,
    private renderer: Renderer2,
    public elementRef: ElementRef,
    private authService: AuthService,
    private router: Router,
    private sidebarService: SidebarService,
    private monCompteService: MonCompteService,
    private profilService: ProfilService,
    private droits: DroitsService,
    private droitsEcole: DroitsEcoleService
  ) {
    this.routerObj = this.router.events.subscribe((event) => {
      if (event instanceof NavigationEnd) {
        // close sidebar on mobile screen after menu select
        this.renderer.removeClass(this.document.body, 'overlay-open');
        this.sidebbarClose();
      }
    });
  }
  @HostListener('window:resize')
  windowResizecall() {
    if (window.innerWidth < 1025) {
      this.renderer.removeClass(this.document.body, 'side-closed');
    }
    this.setMenuHeight();
    this.checkStatuForResize(false);
  }
  @HostListener('document:mousedown', ['$event'])
  onGlobalClick(event: Event): void {
    if (!this.elementRef.nativeElement.contains(event.target)) {
      this.renderer.removeClass(this.document.body, 'overlay-open');
      this.sidebbarClose();
    }
  }
  callToggleMenu(event: Event, length: number) {
    if (length > 0) {
      const parentElement = (event.target as HTMLInputElement).closest('li');
      const activeClass = parentElement?.classList.contains('active');

      if (activeClass) {
        this.renderer.removeClass(parentElement, 'active');
      } else {
        this.renderer.addClass(parentElement, 'active');
      }
    }
  }
  /** Suit le chargement du profil : le nom du rôle dépend de l’établissement. */
  get userType(): string {
    return this.role ? this.profilService.nomRole(this.role) : '';
  }
  ngOnInit() {
    const role = this.authService.sessionValue?.role;
    if (role === Role.ELEVE) {
      this.sidebarItems = [...MENU_ELEVE_PARENT, MENU_DOCUMENTS_FAMILLE, MENU_MES_COURS, MENU_DEVOIRS_ELEVE, MENU_GUIDE];
      this.siUniversite(MENU_ETUDIANT);
    } else if (role === Role.PARENT) {
      this.sidebarItems = [...MENU_ELEVE_PARENT, MENU_DOCUMENTS_FAMILLE, MENU_FRAIS_PARENT, MENU_MESSAGES_PARENT, MENU_RENDEZ_VOUS_PARENT, MENU_GUIDE];
      this.siUniversite(MENU_GARANT, []);
    } else if (role === Role.ENSEIGNANT) {
      this.sidebarItems = [...MENU_ENSEIGNANT, MENU_GUIDE];
      this.siUniversite(MENU_ENSEIGNANT_UNIVERSITE);
      this.ajouterAuMenuDeLEnseignant();
    } else if (role === Role.BIBLIOTHECAIRE) {
      this.sidebarItems = [...MENU_BIBLIOTHECAIRE, MENU_GUIDE];
    } else if (role === Role.SUPER_ADMIN) {
      this.sidebarItems = MENU_SUPER_ADMIN;
    } else if (this.authService.sessionValue) {
      // Rien ne s'affiche avant de connaître les droits : une entrée qui disparaît aussitôt dérouterait.
      this.sidebarItems = [];
      forkJoin([this.sidebarService.getRouteInfo(), this.profilService.charger()]).subscribe(([routes]) => {
        if (this.profilService.moduleActif('LMD')) {
          // Refait quand la direction change les droits du compte.
          this.droitsLus = this.droits.charger().pipe(switchMap(() => this.droits.lus$))
            .subscribe(() => (this.sidebarItems = [...menuUniversite(role!, (d) => this.droits.peut(d)), MENU_GUIDE]));
          return;
        }
        this.droitsLus = this.droitsEcole.charger().pipe(switchMap(() => this.droitsEcole.lus$)).subscribe(() => (this.sidebarItems = [...this.menuEcole(routes), MENU_GUIDE]));
      });
    }
    this.initLeftSidebar();
    this.bodyTag = this.document.body;

    this.monCompteService.consulter().subscribe({
      next: (profil) => {
        this.userFullName = `${profil.prenom} ${profil.nom}`;
        this.role = profil.role;
        if (profil.photo) {
          this.monCompteService.obtenirPhoto().subscribe({
            next: (blob) => (this.userImg = URL.createObjectURL(blob)),
            error: () => {},
          });
        }
      },
    });
  }
  /** Les entrées que ce compte peut ouvrir ; un titre de groupe resté sans entrée disparaît avec elles. */
  private menuEcole(routes: RouteInfo[]): RouteInfo[] {
    const entrees = routes.filter((e) => e.groupTitle
      || ((!e.modules?.length || e.modules.some((m) => this.profilService.moduleActif(m))) && (!e.droits || e.droits.some((d) => this.droitsEcole.peut(d)))));
    return entrees.filter((e, i) => !e.groupTitle || (i + 1 < entrees.length && !entrees[i + 1].groupTitle));
  }
  /** Un enseignant à qui la direction a ouvert un droit trouve l'écran sous son propre menu. */
  private ajouterAuMenuDeLEnseignant() {
    forkJoin([this.sidebarService.getRouteInfo(), this.profilService.charger()]).subscribe(([routes]) => {
      if (this.profilService.moduleActif('LMD')) return;
      this.droitsLus = this.droitsEcole.charger().pipe(switchMap(() => this.droitsEcole.lus$)).subscribe(() => {
        const ajoutees = routes.filter((e) => e.droits?.some((d) => this.droitsEcole.ouvert(d)) && !MENU_ENSEIGNANT.some((m) => m.path === e.path));
        this.sidebarItems = [...MENU_ENSEIGNANT, ...ajoutees, MENU_GUIDE];
      });
    });
  }
  /** Remplace le menu de l'école une fois le profil connu. */
  private siUniversite(menu: RouteInfo[], guide: RouteInfo[] = [MENU_GUIDE]) {
    this.profilService.charger().subscribe(() => {
      if (this.profilService.moduleActif('LMD')) this.sidebarItems = [...menu, ...guide];
    });
  }
  ngOnDestroy() {
    this.routerObj.unsubscribe();
    this.droitsLus?.unsubscribe();
    if (this.userImg) URL.revokeObjectURL(this.userImg);
  }
  initLeftSidebar() {
    // eslint-disable-next-line @typescript-eslint/no-this-alias
    const _this = this;
    // Set menu height
    _this.setMenuHeight();
    _this.checkStatuForResize(true);
  }
  setMenuHeight() {
    this.innerHeight = window.innerHeight;
    const height = this.innerHeight - this.headerHeight;
    this.listMaxHeight = height + '';
    this.listMaxWidth = '500px';
  }
  isOpen() {
    return this.bodyTag.classList.contains('overlay-open');
  }
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  checkStatuForResize(firstTime: boolean) {
    if (window.innerWidth < 1025) {
      this.renderer.addClass(this.document.body, 'sidebar-gone');
    } else {
      this.renderer.removeClass(this.document.body, 'sidebar-gone');
    }
  }
  mouseHover() {
    const body = this.elementRef.nativeElement.closest('body');
    if (body.classList.contains('submenu-closed')) {
      this.renderer.addClass(this.document.body, 'side-closed-hover');
      this.renderer.removeClass(this.document.body, 'submenu-closed');
    }
  }
  mouseOut() {
    const body = this.elementRef.nativeElement.closest('body');
    if (body.classList.contains('side-closed-hover')) {
      this.renderer.removeClass(this.document.body, 'side-closed-hover');
      this.renderer.addClass(this.document.body, 'submenu-closed');
    }
  }

  sidebbarClose() {
    if (window.innerWidth < 1025) {
      this.renderer.addClass(this.document.body, 'sidebar-gone');
    }
  }
}

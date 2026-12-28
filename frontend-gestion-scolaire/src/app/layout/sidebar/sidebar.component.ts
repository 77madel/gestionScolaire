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
import { AuthService, MonCompteService, ProfilService, Role } from '@core';
import { Subscription, switchMap } from 'rxjs';
import { SidebarService } from './sidebar.service';
import { MENU_ENSEIGNANT_UNIVERSITE, MENU_BIBLIOTHECAIRE, MENU_ETUDIANT, MENU_GARANT, menuUniversite } from '../../universite/menu-universite';
import { DroitsService } from '../../universite/droits/droits.service';

/** Libellés affichés pour chaque rôle (cf. mon-compte.component.ts, même mapping). */
const LIBELLES_ROLE: Record<Role, string> = {
  [Role.ADMINISTRATEUR]: 'Administrateur',
  [Role.SECRETARIAT]: 'Secrétariat',
  [Role.RESPONSABLE_PEDAGOGIQUE]: 'Responsable pédagogique',
  [Role.ENSEIGNANT]: 'Enseignant',
  [Role.ELEVE]: 'Élève',
  [Role.PARENT]: 'Parent',
  [Role.BIBLIOTHECAIRE]: 'Bibliothécaire',
  [Role.SUPER_ADMIN]: 'Super administrateur',
};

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
];

/** Entrées du menu de l'école que le serveur refuse à ces rôles (SecurityConfig). */
const ENTREES_REFUSEES: Partial<Record<Role, string[]>> = {
  [Role.SECRETARIAT]: ['/ecole/decisions-fin-annee', '/ecole/examens', '/ecole/utilisateurs', '/ecole/transferts-eleves'],
  [Role.RESPONSABLE_PEDAGOGIQUE]: ['/ecole/utilisateurs', '/ecole/transferts-eleves'],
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
  public sidebarItems!: RouteInfo[];
  public innerHeight?: number;
  public bodyTag!: HTMLElement;
  listMaxHeight?: string;
  listMaxWidth?: string;
  userFullName?: string;
  userImg?: string;
  userType?: string;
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
    private droits: DroitsService
  ) {
    this.routerObj = this.router.events.subscribe((event) => {
      if (event instanceof NavigationEnd) {
        // close sidebar on mobile screen after menu select
        this.renderer.removeClass(this.document.body, 'overlay-open');
        this.sidebbarClose();
      }
    });
  }
  @HostListener('window:resize', ['$event'])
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
  ngOnInit() {
    const role = this.authService.sessionValue?.role;
    if (role === Role.ELEVE) {
      this.sidebarItems = [...MENU_ELEVE_PARENT, MENU_MES_COURS, MENU_DEVOIRS_ELEVE, MENU_GUIDE];
      this.siUniversite(MENU_ETUDIANT);
    } else if (role === Role.PARENT) {
      this.sidebarItems = [...MENU_ELEVE_PARENT, MENU_GUIDE];
      this.siUniversite(MENU_GARANT, []);
    } else if (role === Role.ENSEIGNANT) {
      this.sidebarItems = [...MENU_ENSEIGNANT, MENU_GUIDE];
      this.siUniversite(MENU_ENSEIGNANT_UNIVERSITE);
    } else if (role === Role.BIBLIOTHECAIRE) {
      this.sidebarItems = [...MENU_BIBLIOTHECAIRE, MENU_GUIDE];
    } else if (role === Role.SUPER_ADMIN) {
      this.sidebarItems = MENU_SUPER_ADMIN;
    } else if (this.authService.sessionValue) {
      this.sidebarService.getRouteInfo().subscribe((routes: RouteInfo[]) => {
        const refusees = (role && ENTREES_REFUSEES[role]) || [];
        this.sidebarItems = [...routes.filter((sidebarItem) => sidebarItem && !sidebarItem.modules?.length && !refusees.includes(sidebarItem.path)), MENU_GUIDE];
        // Entrées liées à un module (DEF, BAC...) : ajoutées une fois le profil connu.
        this.profilService.charger().subscribe(() => {
          if (this.profilService.moduleActif('LMD')) {
            // Refait quand la direction change les droits du compte.
            this.droitsLus = this.droits.charger().pipe(switchMap(() => this.droits.lus$))
              .subscribe(() => (this.sidebarItems = [...menuUniversite(role!, (d) => this.droits.peut(d)), MENU_GUIDE]));
            return;
          }
          const visible = (item: RouteInfo) =>
            !item.modules?.length || item.modules.some((m) => this.profilService.moduleActif(m));
          this.sidebarItems = [...routes.filter((item) => item && visible(item) && !refusees.includes(item.path)), MENU_GUIDE];
        });
      });
    }
    this.initLeftSidebar();
    this.bodyTag = this.document.body;

    this.monCompteService.consulter().subscribe({
      next: (profil) => {
        this.userFullName = `${profil.prenom} ${profil.nom}`;
        this.userType = LIBELLES_ROLE[profil.role];
        if (profil.photo) {
          this.monCompteService.obtenirPhoto().subscribe({
            next: (blob) => (this.userImg = URL.createObjectURL(blob)),
            error: () => {},
          });
        }
      },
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

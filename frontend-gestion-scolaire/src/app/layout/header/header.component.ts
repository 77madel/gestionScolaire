import { NgClass } from '@angular/common';
import {
  Component,
  Inject,
  ElementRef,
  OnInit,
  OnDestroy,
  Renderer2,
  AfterViewInit,
  DOCUMENT
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TranslateModule } from '@ngx-translate/core';
import { NgScrollbar } from 'ngx-scrollbar';
import { NgbDropdown, NgbDropdownToggle, NgbDropdownMenu } from '@ng-bootstrap/ng-bootstrap';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Subscription, timer } from 'rxjs';
import {
  AuthService,
  InConfiguration,
  LanguageService,
  RightSidebarService,
  MonCompteService,
  NotificationInterneService,
  NotificationInterneDto,
  TypeNotificationInterne,
} from '@core';
import { ConfigService } from '@config/config.service';


@Component({
    selector: 'app-header',
    templateUrl: './header.component.html',
    styleUrls: ['./header.component.sass'],
    imports: [
        FeatherModule,
        FormsModule,
        NgbDropdown,
        NgbDropdownToggle,
        NgbDropdownMenu,
        NgClass,
        NgScrollbar,
        RouterLink,
        TranslateModule,
    ],
    providers: [RightSidebarService]
})
export class HeaderComponent implements OnInit, AfterViewInit, OnDestroy {
  public config!: InConfiguration;
  isNavbarCollapsed = true;
  flagvalue: string | string[] | undefined;
  countryName: string | string[] = [];
  langStoreValue?: string;
  defaultFlag?: string;
  isOpenSidebar?: boolean;
  docElement?: HTMLElement;
  isFullScreen = false;

  readonly TypeNotificationInterne = TypeNotificationInterne;
  notifications: NotificationInterneDto[] = [];
  nonLues = 0;
  private rafraichissement?: Subscription;

  /** Photo de profil de l'utilisateur connecté, si renseignée - sinon l'image par défaut reste affichée. */
  photoProfilUrl: string | null = null;

  constructor(
    @Inject(DOCUMENT) private document: Document,
    private renderer: Renderer2,
    public elementRef: ElementRef,
    private rightSidebarService: RightSidebarService,
    private configService: ConfigService,
    private authService: AuthService,
    private router: Router,
    public languageService: LanguageService,
    private notificationInterneService: NotificationInterneService,
    private monCompteService: MonCompteService
  ) { }

  /** Français en langue principale ; anglais disponible en option - cf. "Multilinguisme". */
  listLang = [
    { text: 'Français', flag: 'assets/images/flags/france.svg', lang: 'fr' },
    { text: 'English', flag: 'assets/images/flags/us.jpg', lang: 'en' },
  ];

  ngOnInit() {
    this.config = this.configService.configData;
    this.docElement = document.documentElement;

    this.langStoreValue = localStorage.getItem('lang') as string;
    const val = this.listLang.filter((x) => x.lang === this.langStoreValue);
    this.countryName = val.map((element) => element.text);
    if (val.length === 0) {
      if (this.flagvalue === undefined) {
        this.defaultFlag = 'assets/images/flags/france.svg';
      }
    } else {
      this.flagvalue = val.map((element) => element.flag);
    }

    // Rafraîchit le badge/la liste au chargement puis toutes les 30 s (pas de push temps réel disponible).
    this.rafraichissement = timer(0, 30000).subscribe(() => this.chargerNotifications());

    if (this.authService.estConnecte) {
      this.monCompteService.consulter().subscribe({
        next: (profil) => {
          if (profil.photo) {
            this.monCompteService.obtenirPhoto().subscribe({
              next: (blob) => (this.photoProfilUrl = URL.createObjectURL(blob)),
              error: () => {},
            });
          }
        },
        error: () => {},
      });
    }
  }

  ngOnDestroy(): void {
    this.rafraichissement?.unsubscribe();
    if (this.photoProfilUrl) URL.revokeObjectURL(this.photoProfilUrl);
  }

  private chargerNotifications(): void {
    this.notificationInterneService.compterNonLues().subscribe({ next: (n) => (this.nonLues = n) });
    this.notificationInterneService.findMesNotifications({ size: 8 }).subscribe({
      next: (page) => (this.notifications = page.content),
    });
  }

  ouvrirNotification(notification: NotificationInterneDto): void {
    if (!notification.lue) {
      this.notificationInterneService.marquerLue(notification.id).subscribe({
        next: () => {
          notification.lue = true;
          this.nonLues = Math.max(0, this.nonLues - 1);
        },
      });
    }
    if (notification.lienCible) {
      this.router.navigateByUrl(notification.lienCible);
    }
  }

  toutMarquerLu(): void {
    this.notificationInterneService.marquerToutLu().subscribe({
      next: () => {
        this.notifications.forEach((n) => (n.lue = true));
        this.nonLues = 0;
      },
    });
  }

  iconePourType(type: TypeNotificationInterne): string {
    switch (type) {
      case TypeNotificationInterne.ABSENCE: return 'calendar';
      case TypeNotificationInterne.NOTE: return 'edit-3';
      case TypeNotificationInterne.BULLETIN: return 'file-text';
      case TypeNotificationInterne.DEVOIR: return 'edit-3';
      default: return 'info';
    }
  }

  tempsEcoule(dateIso: string): string {
    const diffMs = Date.now() - new Date(dateIso).getTime();
    const minutes = Math.floor(diffMs / 60000);
    if (minutes < 1) return "À l'instant";
    if (minutes < 60) return `Il y a ${minutes} min`;
    const heures = Math.floor(minutes / 60);
    if (heures < 24) return `Il y a ${heures} h`;
    const jours = Math.floor(heures / 24);
    if (jours === 1) return 'Hier';
    return `Il y a ${jours} j`;
  }

  ngAfterViewInit() {
    // set theme on startup
    if (localStorage.getItem('theme')) {
      this.renderer.removeClass(this.document.body, this.config.layout.variant);
      this.renderer.addClass(
        this.document.body,
        localStorage.getItem('theme') as string
      );
    } else {
      this.renderer.addClass(this.document.body, this.config.layout.variant);
    }

    if (localStorage.getItem('menuOption')) {
      this.renderer.addClass(
        this.document.body,
        localStorage.getItem('menuOption') as string
      );
    } else {
      this.renderer.addClass(
        this.document.body,
        this.config.layout.sidebar.backgroundColor + '-sidebar'
      );
    }

    if (localStorage.getItem('sidebar_status')) {
      if (localStorage.getItem('sidebar_status') === 'close') {
        this.renderer.addClass(this.document.body, 'side-closed');
        this.renderer.addClass(this.document.body, 'submenu-closed');
      } else {
        this.renderer.removeClass(this.document.body, 'side-closed');
        this.renderer.removeClass(this.document.body, 'submenu-closed');
      }
    } else {
      if (this.config.layout.sidebar.collapsed === true) {
        this.renderer.addClass(this.document.body, 'side-closed');
        this.renderer.addClass(this.document.body, 'submenu-closed');
      }
    }
  }
  callFullscreen() {
    if (!this.isFullScreen) {
      if (this.docElement?.requestFullscreen != null) {
        this.docElement?.requestFullscreen();
      }
    } else {
      document.exitFullscreen();
    }
    this.isFullScreen = !this.isFullScreen;
  }
  setLanguage(text: string, lang: string, flag: string) {
    this.countryName = text;
    this.flagvalue = flag;
    this.langStoreValue = lang;
    this.languageService.setLanguage(lang);
  }
  mobileMenuSidebarOpen(event: Event, className: string) {
    if (window.innerWidth < 1025) {
      const hasClass = (event.target as HTMLInputElement).classList.contains(
        className
      );
      if (hasClass) {
        this.renderer.removeClass(this.document.body, className);
        this.renderer.addClass(this.document.body, 'sidebar-gone');
      } else {
        this.renderer.addClass(this.document.body, className);
        this.renderer.removeClass(this.document.body, 'sidebar-gone');
      }
    } else {
      const hasClass = this.document.body.classList.contains('side-closed');
      if (hasClass) {
        this.renderer.removeClass(this.document.body, 'side-closed');
        this.renderer.removeClass(this.document.body, 'submenu-closed');
      } else {
        this.renderer.addClass(this.document.body, 'side-closed');
        this.renderer.addClass(this.document.body, 'submenu-closed');
      }
    }
  }
  public toggleRightSidebar(): void {
    this.rightSidebarService.sidebarState.subscribe((isRunning) => {
      this.isOpenSidebar = isRunning;
    });

    this.rightSidebarService.setRightSidebar(
      (this.isOpenSidebar = !this.isOpenSidebar)
    );
  }
  logout() {
    this.authService.logout();
    this.router.navigate(['/authentication/signin']);
  }
}

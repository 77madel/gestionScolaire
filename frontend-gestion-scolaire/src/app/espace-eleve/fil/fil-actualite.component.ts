import { AfterViewInit, Component, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { NotificationInterneDto, NotificationInterneService, Page } from '@core';

/** Groupe de cartes pour une même journée (séparateur centré "Aujourd'hui" / "Hier" / "14.10.2026"). */
interface GroupeJour {
  dateIso: string;
  libelle: string;
  items: NotificationInterneDto[];
}

/** Espace élève/parent "Fil d'actualité" (page "Journal") - cf. EspaceEleveNotificationController. */
@Component({
  selector: 'app-fil-actualite',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './fil-actualite.component.html',
  styleUrls: ['./fil-actualite.component.scss'],
})
export class FilActualiteComponent implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('sentinelle') sentinelleRef?: ElementRef<HTMLElement>;

  private notifications: NotificationInterneDto[] = [];
  groupes: GroupeJour[] = [];

  page = 0;
  private readonly taillePage = 15;
  derniereReponse: Page<NotificationInterneDto> | null = null;

  chargement = true;
  chargementPlus = false;
  erreur = '';

  private observateur?: IntersectionObserver;

  constructor(private notificationService: NotificationInterneService, private router: Router) {}

  ngOnInit(): void {
    this.charger(true);
  }

  ngAfterViewInit(): void {
    if (!this.sentinelleRef) return;
    this.observateur = new IntersectionObserver(
      (entrees) => {
        if (entrees[0]?.isIntersecting) this.chargerPlus();
      },
      { rootMargin: '200px' }
    );
    this.observateur.observe(this.sentinelleRef.nativeElement);
  }

  ngOnDestroy(): void {
    this.observateur?.disconnect();
  }

  chargerPlus(): void {
    if (this.chargementPlus || this.chargement || !this.derniereReponse || this.derniereReponse.last) return;
    this.page += 1;
    this.charger(false);
  }

  toutMarquerLu(): void {
    this.notificationService.marquerToutLu().subscribe({
      next: () => {
        this.notifications = this.notifications.map((n) => ({ ...n, lue: true }));
        this.reconstruireGroupes();
      },
    });
  }

  /** Clic sur la carte (hors bouton) : marque lue sans naviguer. */
  marquerLueSeulement(notification: NotificationInterneDto): void {
    if (notification.lue) return;
    this.notificationService.marquerLue(notification.id).subscribe({ next: (maj) => this.remplacer(maj) });
  }

  /** Clic sur le bouton "OUVRIR LE JOURNAL" : marque lue puis navigue vers le journal filtré. */
  ouvrirJournal(notification: NotificationInterneDto, evenement: Event): void {
    evenement.stopPropagation();
    if (!notification.lue) {
      this.notificationService.marquerLue(notification.id).subscribe({
        next: (maj) => {
          this.remplacer(maj);
          this.naviguer(notification);
        },
        error: () => this.naviguer(notification),
      });
    } else {
      this.naviguer(notification);
    }
  }

  private naviguer(notification: NotificationInterneDto): void {
    if (notification.lienCible) {
      this.router.navigateByUrl(notification.lienCible);
    }
  }

  private remplacer(maj: NotificationInterneDto): void {
    this.notifications = this.notifications.map((n) => (n.id === maj.id ? maj : n));
    this.reconstruireGroupes();
  }

  private charger(reset: boolean): void {
    if (reset) {
      this.chargement = true;
      this.notifications = [];
    } else {
      this.chargementPlus = true;
    }
    this.erreur = '';

    this.notificationService.findMesNotifications({ page: this.page, size: this.taillePage }).subscribe({
      next: (reponse) => {
        this.derniereReponse = reponse;
        this.notifications = reset ? reponse.content : [...this.notifications, ...reponse.content];
        this.reconstruireGroupes();
        this.chargement = false;
        this.chargementPlus = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger vos notifications.';
        this.chargement = false;
        this.chargementPlus = false;
      },
    });
  }

  trackByGroupe(_index: number, groupe: GroupeJour): string {
    return groupe.dateIso;
  }

  trackByNotification(_index: number, notification: NotificationInterneDto): string {
    return notification.id;
  }

  private reconstruireGroupes(): void {
    const aujourdHui = this.dateIso(new Date());
    const hier = this.dateIso(new Date(Date.now() - 24 * 60 * 60 * 1000));

    const groupes: GroupeJour[] = [];
    for (const notification of this.notifications) {
      const dateIso = notification.dateCreation.slice(0, 10);
      const dernier = groupes[groupes.length - 1];
      if (dernier && dernier.dateIso === dateIso) {
        dernier.items.push(notification);
      } else {
        const libelle = dateIso === aujourdHui ? "Aujourd'hui" : dateIso === hier ? 'Hier' : this.formaterDate(dateIso);
        groupes.push({ dateIso, libelle, items: [notification] });
      }
    }
    this.groupes = groupes;
  }

  private dateIso(date: Date): string {
    return date.toISOString().slice(0, 10);
  }

  private formaterDate(dateIso: string): string {
    const [annee, mois, jour] = dateIso.split('-');
    return `${jour}.${mois}.${annee}`;
  }
}

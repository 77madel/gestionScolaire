import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EtablissementResumeDto, EtablissementService, JournalAuditDto, JournalAuditService } from '@core';

/** Écran plateforme (rôle SUPER_ADMIN) : activité de TOUS les établissements, filtrable. */
@Component({
  selector: 'app-journal-audit-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './journal-audit-list.component.html',
  styleUrls: ['./journal-audit-list.component.scss'],
})
export class JournalAuditListComponent implements OnInit {
  entrees: JournalAuditDto[] = [];
  etablissements: EtablissementResumeDto[] = [];
  chargement = true;
  erreur = '';

  etablissementId = '';
  action = '';
  entiteConcernee = '';
  depuis = '';
  jusqua = '';

  page = 0;
  readonly taille = 20;
  totalPages = 0;
  totalElements = 0;

  constructor(
    private journalAuditService: JournalAuditService,
    private etablissementService: EtablissementService,
    private route: ActivatedRoute,
  ) {}

  ngOnInit(): void {
    this.etablissementId = this.route.snapshot.queryParamMap.get('etablissementId') ?? '';
    this.etablissementService.listerTous().subscribe({ next: (etablissements) => (this.etablissements = etablissements) });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.journalAuditService
      .listerPlateforme(
        {
          etablissementId: this.etablissementId || undefined,
          action: this.action || undefined,
          entiteConcernee: this.entiteConcernee || undefined,
          depuis: this.depuis ? `${this.depuis}T00:00:00` : undefined,
          jusqua: this.jusqua ? `${this.jusqua}T23:59:59` : undefined,
        },
        { page: this.page, size: this.taille },
      )
      .subscribe({
        next: (page) => {
          this.entrees = page.content;
          this.totalPages = page.totalPages;
          this.totalElements = page.totalElements;
          this.chargement = false;
        },
        error: () => {
          this.erreur = "Impossible de charger le journal d'audit.";
          this.chargement = false;
        },
      });
  }

  filtrer(): void {
    this.page = 0;
    this.charger();
  }

  reinitialiser(): void {
    this.etablissementId = '';
    this.action = '';
    this.entiteConcernee = '';
    this.depuis = '';
    this.jusqua = '';
    this.filtrer();
  }

  pagePrecedente(): void {
    if (this.page > 0) {
      this.page--;
      this.charger();
    }
  }

  pageSuivante(): void {
    if (this.page + 1 < this.totalPages) {
      this.page++;
      this.charger();
    }
  }

  nomEtablissement(id: string): string {
    return this.etablissements.find((e) => e.id === id)?.nom ?? id;
  }

  nomUtilisateur(entree: JournalAuditDto): string {
    if (!entree.utilisateurNom && !entree.utilisateurPrenom) {
      return '—';
    }
    return `${entree.utilisateurPrenom ?? ''} ${entree.utilisateurNom ?? ''}`.trim();
  }
}

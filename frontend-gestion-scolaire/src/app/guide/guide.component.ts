import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService, DroitsEcoleService, ProfilService, Role } from '@core';
import { forkJoin } from 'rxjs';
import { SidebarService } from '../layout/sidebar/sidebar.service';
import { GUIDE_ETUDIANT } from '../universite/guide-universite';
import { GUIDE_PAR_ROLE, SectionGuide } from './guide-content';

/**
 * Page d'aide unique, accessible à tout rôle connecté (pas de restriction RoleGuard - cf.
 * app.routes.ts, même principe que /mon-compte) : le contenu affiché dépend du rôle réellement
 * connecté, chacun n'y voit que ce qui concerne sa propre part du dashboard.
 */
@Component({
  selector: 'app-guide',
  templateUrl: './guide.component.html',
  styleUrls: ['./guide.component.scss'],
  imports: [CommonModule, RouterLink, FeatherModule],
})
export class GuideComponent implements OnInit {
  libelleRole = '';
  intro = '';
  sections: SectionGuide[] = [];

  constructor(private authService: AuthService, private profilService: ProfilService, private droits: DroitsEcoleService, private sidebarService: SidebarService) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    if (!role) {
      return;
    }
    this.profilService.charger().subscribe(() => {
      this.libelleRole = this.profilService.nomDeMonRole();
      const guide = role === Role.ELEVE && this.profilService.moduleActif('LMD') ? GUIDE_ETUDIANT : GUIDE_PAR_ROLE[role];
      this.intro = guide.intro;
      if (this.profilService.moduleActif('LMD')) {
        this.sections = guide.sections;
        return;
      }
      // Une école règle les droits de chacun : le guide ne parle que des écrans que ce compte peut ouvrir.
      forkJoin([this.sidebarService.getRouteInfo(), this.droits.charger()]).subscribe(([routes]) => {
        this.sections = guide.sections.filter((s) => routes.find((r) => r.path === s.lien)?.droits?.some((d) => this.droits.peut(d)) ?? true);
      });
    });
  }
}

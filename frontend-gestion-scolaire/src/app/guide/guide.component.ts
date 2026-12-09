import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService } from '@core';
import { GUIDE_PAR_ROLE, LIBELLES_ROLE_GUIDE, SectionGuide } from './guide-content';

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

  constructor(private authService: AuthService) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    if (!role) {
      return;
    }
    this.libelleRole = LIBELLES_ROLE_GUIDE[role];
    const guide = GUIDE_PAR_ROLE[role];
    this.intro = guide.intro;
    this.sections = guide.sections;
  }
}

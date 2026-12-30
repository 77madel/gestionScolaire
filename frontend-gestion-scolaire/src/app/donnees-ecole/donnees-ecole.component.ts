import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DONNEES_CONSERVEES, DonneesEcoleService, PageDonneesDto, TypeDonneeConservee, duree } from '@core';

/** Page publique : les données gardées par l'école, pourquoi, combien de temps, et les droits des familles (DCP-02). */
@Component({
  selector: 'app-donnees-ecole',
  imports: [RouterLink],
  template: `
    <main class="page">
      @if (page; as p) {
        <header class="mb-3"><h1 class="h4 mb-0">{{ p.ecole }}</h1><div class="text-muted">Les données de votre enfant</div></header>
        <div class="carte-arrondie">
          <h2 class="h6">Qui en est responsable ?</h2>
          <p>{{ p.responsable || p.ecole }}@if (p.contact) {, à joindre ici : <strong class="text-break">{{ p.contact }}</strong>}.@if (p.recepisse) { Déclaration à l'APDP : {{ p.recepisse }}. }</p>

          <h2 class="h6">Quelles données ?</h2>
          <ul>
            <li>Le nom, la naissance, l'adresse et la photo de l'élève.</li>
            <li>Le nom et le téléphone des parents ou des responsables.</li>
            <li>Les pièces du dossier, comme l'acte de naissance.</li>
            <li>La classe, les absences, les notes, les bulletins et la vie à l'école.</li>
            <li>Les frais et les paiements.</li>
            <li>Si vous le voulez bien : la santé et la personne à appeler en urgence. Seules quelques personnes les voient.</li>
          </ul>
          <p>L'école ne demande ni la religion, ni l'ethnie.</p>

          <h2 class="h6">Pourquoi ?</h2>
          <p>Pour inscrire l'élève, suivre sa scolarité, vous prévenir et délivrer ses documents. Ces données ne sont pas vendues et ne servent pas à la publicité.</p>

          <h2 class="h6">Qui les voit ?</h2>
          <p>Le personnel de l'école, chacun selon son travail, et vous. L'administration de l'éducation reçoit ce que la loi demande.
            L'équipe technique de DoniSo y accède seulement pour faire fonctionner l'application. Les messages passent par WhatsApp ou par un opérateur de SMS.</p>

          <h2 class="h6">Combien de temps ?</h2>
          <p class="mb-1">Le dossier scolaire et les bulletins sont gardés, pour pouvoir prouver la scolarité. Les paiements sont gardés comme la loi le demande.</p>
          @if (durees.length) { <p class="mb-1">Ceci est effacé après un délai :</p><ul>@for (d of durees; track d.nom) { <li>{{ d.nom }} : {{ d.duree }}.</li> }</ul> }

          <h2 class="h6">Vos droits</h2>
          <p>Vous pouvez demander à voir ces données, à les corriger, à les faire effacer, ou refuser une utilisation, comme la photo.
            C'est la loi n° 2013-015 du 21 mai 2013. Si vous avez un compte, <a routerLink="/espace-eleve/donnees">faites votre demande ici</a>. Sinon, adressez-vous à l'école.
            Sans réponse satisfaisante, vous pouvez saisir l'Autorité de protection des données à caractère personnel (APDP).</p>
          @if (p.complement) { <h2 class="h6">En plus</h2><p class="complement">{{ p.complement }}</p> }
        </div>
      } @else if (erreur) { <div class="carte-arrondie"><p class="mb-0">{{ erreur }}</p></div> }
      @else { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
    </main>
  `,
  styles: [':host { display: block; min-height: 100vh; padding: 1.5rem 1rem; } .page { max-width: 760px; margin: 0 auto; } .complement { white-space: pre-line; }'],
  styleUrls: ['../ecole/_ui-ecole.scss'],
})
export class DonneesEcoleComponent implements OnInit {
  page: PageDonneesDto | null = null;
  durees: { nom: string; duree: string }[] = [];
  erreur = '';

  constructor(private service: DonneesEcoleService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.service.page(this.route.snapshot.paramMap.get('ecole') as string).subscribe({
      next: (p) => {
        this.page = p;
        this.durees = (Object.keys(DONNEES_CONSERVEES) as TypeDonneeConservee[]).filter((t) => p.durees[t]).map((t) => ({ nom: DONNEES_CONSERVEES[t].famille, duree: duree(p.durees[t]!) }));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}

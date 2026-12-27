import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { confirmer, executer } from '../confirmation';
import { SyllabusComponent } from '../programmes/syllabus.component';
import { CahierDto, Champs, DevoirDto, EspaceCoursDto, FORMATS_ACCEPTES, SupportDto, etatDevoir, poids } from './cours.model';
import { CoursService } from './cours.service';
import { SaisieCahierComponent } from './saisie-cahier.component';
import { SaisieDevoirComponent } from './saisie-devoir.component';
import { SaisieSupportComponent } from './saisie-support.component';

type Onglet = 'DOCUMENTS' | 'CAHIER' | 'DEVOIRS' | 'PROGRAMME';

/** Un cours : documents, cahier de textes, devoirs et programme, pour celui qui le donne, le suit ou le contrôle. */
@Component({
  selector: 'app-espace-cours',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, SaisieSupportComponent, SaisieCahierComponent, SaisieDevoirComponent, SyllabusComponent],
  templateUrl: './espace-cours.component.html',
  styleUrls: ['../universite.scss'],
})
export class EspaceCoursComponent implements OnInit {
  espace: EspaceCoursDto | null = null;
  onglet: Onglet = 'DOCUMENTS';
  /** Formulaire ouvert : ajout, ou correction de cet élément. */
  saisie: 'AJOUT' | SupportDto | CahierDto | null = null;
  /** Devoir que l'étudiant est en train de remettre. */
  aRemettre: DevoirDto | null = null;
  fichier: File | null = null;
  commentaire = '';
  envoi = false;
  erreur = '';
  readonly etudiant: boolean;
  readonly poids = poids;
  readonly etat = etatDevoir;
  readonly formats = FORMATS_ACCEPTES;
  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly service: CoursService, private route: ActivatedRoute, auth: AuthService) {
    this.etudiant = auth.sessionValue?.role === Role.ELEVE;
  }

  ngOnInit(): void {
    this.route.paramMap.pipe(switchMap((p) => this.service.espace(p.get('annee')!, p.get('ec')!, this.etudiant)), takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (e) => this.montrer(e), error: (e: Error) => (this.erreur = e.message) });
  }

  montrer(e: EspaceCoursDto): void {
    this.espace = e;
    this.saisie = null;
    this.aRemettre = null;
    this.fichier = null;
    this.commentaire = '';
  }

  get onglets(): { cle: Onglet; nom: string; nombre: number | null }[] {
    const e = this.espace!;
    return [
      { cle: 'DOCUMENTS', nom: 'Documents', nombre: e.supports.length },
      { cle: 'CAHIER', nom: 'Cahier de textes', nombre: e.cahier.length },
      { cle: 'DEVOIRS', nom: 'Devoirs', nombre: e.devoirs.length },
      { cle: 'PROGRAMME', nom: 'Programme', nombre: null },
    ];
  }

  changer(onglet: Onglet): void {
    this.onglet = onglet;
    this.saisie = null;
    this.aRemettre = null;
  }

  get supportModifie(): SupportDto | null {
    return this.saisie === 'AJOUT' ? null : (this.saisie as SupportDto);
  }

  get pageModifiee(): CahierDto | null {
    return this.saisie === 'AJOUT' ? null : (this.saisie as CahierDto);
  }

  retirerSupport(s: SupportDto): void {
    this.agir(confirmer(`Retirer « ${s.titre} » ?`, 'Retirer', 'Les étudiants ne pourront plus le télécharger.').pipe(switchMap(() => this.service.retirerSupport(s.id))));
  }

  retirerPage(p: CahierDto): void {
    this.agir(confirmer('Retirer cette page du cahier de textes ?', 'Retirer').pipe(switchMap(() => this.service.retirerDuCahier(p.id))));
  }

  creerDevoir(d: { champs: Champs; fichier: File | null }): void {
    this.agir(this.service.creerDevoir(this.espace!.cours, d.champs, d.fichier));
  }

  ouvrirDepot(d: DevoirDto): void {
    this.aRemettre = d;
    this.fichier = null;
    this.commentaire = d.mien?.commentaire ?? '';
  }

  remettre(): void {
    this.agir(this.service.remettre(this.aRemettre!.id, this.commentaire.trim(), this.fichier!), () =>
      Swal.fire({ icon: 'success', title: 'Travail remis', text: 'Télécharge ton accusé de dépôt : il prouve ce que tu as remis, et quand.' }));
  }

  private agir(action: Observable<EspaceCoursDto>, ensuite: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (e) => {
      this.montrer(e);
      ensuite();
    });
  }
}

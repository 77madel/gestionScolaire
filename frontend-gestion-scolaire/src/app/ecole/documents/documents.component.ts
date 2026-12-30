import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AnneeScolaireService, AuthService, ClasseDto, ClasseService, DocumentsEcoleService, EleveDto, EleveService, FORMULAIRE, Role, executer } from '@core';
import { AnciensElevesComponent } from './anciens-eleves.component';
import { DocumentsEleveComponent } from './documents-eleve.component';
import { ModelesDocumentsComponent } from './modeles-documents.component';
import { RegistreDocumentsComponent } from './registre-documents.component';

/** Documents administratifs : les délivrer, les retrouver, et retrouver les anciens élèves. */
@Component({
  selector: 'app-documents-ecole',
  imports: [FORMULAIRE, RouterLink, DocumentsEleveComponent, RegistreDocumentsComponent, AnciensElevesComponent, ModelesDocumentsComponent],
  templateUrl: './documents.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class DocumentsEcoleComponent implements OnInit {
  readonly onglets: { cle: string; libelle: string }[];
  onglet = 'delivrer';
  recherche = '';
  eleves: EleveDto[] | null = null;
  eleve: EleveDto | null = null;
  classes: ClasseDto[] = [];
  classeId = '';
  occupe = false;
  private anneeId = '';

  constructor(private service: DocumentsEcoleService, private elevesService: EleveService, private classesService: ClasseService, private annees: AnneeScolaireService, private route: ActivatedRoute, auth: AuthService) {
    this.onglets = [{ cle: 'delivrer', libelle: 'Délivrer' }, { cle: 'registre', libelle: 'Registre' }, { cle: 'anciens', libelle: 'Anciens élèves' }];
    if (auth.sessionValue?.role === Role.ADMINISTRATEUR) this.onglets.push({ cle: 'modeles', libelle: 'Modèles et signature' });
  }

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((p) => {
      this.onglet = this.onglets.find((o) => o.cle === p.get('onglet'))?.cle ?? 'delivrer';
      const id = p.get('eleve');
      this.eleves = null;
      if (!id) this.eleve = null;
      else executer(this.elevesService.findById(id), (e) => (this.eleve = e));
    });
    this.annees.findActive().pipe(switchMap((a) => { this.anneeId = a.id; return this.classesService.findByAnneeScolaire(a.id, { size: 200 }); })).subscribe({
      next: (p) => (this.classes = p.content.sort((a, b) => a.nom.localeCompare(b.nom, 'fr', { numeric: true }))), error: () => undefined,
    });
  }

  chercher(): void {
    executer(this.elevesService.findAll({ q: this.recherche.trim(), size: 10 }), (p) => (this.eleves = p.content));
  }

  imprimerListe(): void {
    this.occupe = true;
    executer(this.service.delivrer({ type: 'LISTE_CLASSE', classeId: this.classeId, anneeScolaireId: this.anneeId }), (d) => {
      this.occupe = false;
      this.service.montrer(d);
    }, () => (this.occupe = false));
  }
}

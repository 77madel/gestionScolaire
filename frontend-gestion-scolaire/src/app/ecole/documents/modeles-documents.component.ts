import { Component, OnDestroy, OnInit } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { DocumentsEcoleService, FORMULAIRE, ModeleDocumentDto, ReglagesDocumentsDto, confirmer, executer } from '@core';
import { ChoixFichierComponent } from '../partage/choix-fichier.component';

type Image = 'signature' | 'cachet';

/** En-tête, signature, cachet et textes : chaque école écrit les siens. */
@Component({
  selector: 'app-modeles-documents',
  imports: [FORMULAIRE, ChoixFichierComponent],
  templateUrl: './modeles-documents.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ModelesDocumentsComponent implements OnInit, OnDestroy {
  readonly images: Image[] = ['signature', 'cachet'];
  r: ReglagesDocumentsDto | null = null;
  modele: ModeleDocumentDto | null = null;
  apercus: Partial<Record<Image, string>> = {};
  occupe = false;

  constructor(private service: DocumentsEcoleService) {}

  ngOnInit(): void {
    executer(this.service.reglages(), (r) => {
      this.r = r;
      this.choisir(r.modeles[0]);
      this.images.filter((q) => r[q]).forEach((q) => this.montrer(q));
    });
  }

  ngOnDestroy(): void {
    Object.values(this.apercus).forEach((u) => URL.revokeObjectURL(u));
  }

  /** Une copie : ce qui n'est pas enregistré est perdu en changeant de document. */
  choisir(m: ModeleDocumentDto): void {
    this.modele = { ...m };
  }

  enregistrer(): void {
    const reglage = (this.r as ReglagesDocumentsDto).reglage;
    this.faire(this.service.regler(reglage), 'Réglages enregistrés', (r) => ((this.r as ReglagesDocumentsDto).reglage = r.reglage));
  }

  ecrire(): void {
    this.faire(this.service.ecrire(this.modele as ModeleDocumentDto), 'Texte enregistré', (r) => this.reprendre(r));
  }

  voir(): void {
    this.service.apercu(this.modele as ModeleDocumentDto);
  }

  revenir(): void {
    const type = (this.modele as ModeleDocumentDto).type;
    executer(confirmer('Revenir au texte de départ ?', 'Revenir', 'Votre texte est perdu.').pipe(switchMap(() => this.service.revenir(type))), (r) => this.reprendre(r));
  }

  /** Ajoute la variable là où se trouve le curseur. */
  inserer(champ: HTMLTextAreaElement, nom: string): void {
    champ.setRangeText(`{${nom}}`, champ.selectionStart, champ.selectionEnd, 'end');
    champ.dispatchEvent(new Event('input'));
    champ.focus();
  }

  deposer(q: Image, fichier: File): void {
    this.faire(this.service.deposer(q, fichier), 'Image enregistrée', () => this.montrer(q));
  }

  retirer(q: Image): void {
    executer(confirmer(`Retirer ${q === 'signature' ? 'la signature' : 'le cachet'} ?`, 'Retirer', 'Les documents déjà délivrés seront aussi réimprimés sans cette image.').pipe(switchMap(() => this.service.retirer(q))), () => this.oublier(q));
  }

  private reprendre(r: ReglagesDocumentsDto): void {
    (this.r as ReglagesDocumentsDto).modeles = r.modeles;
    this.choisir(r.modeles.find((m) => m.type === this.modele?.type) ?? r.modeles[0]);
  }

  private montrer(q: Image): void {
    executer(this.service.image(q), (b) => {
      this.oublier(q);
      this.apercus[q] = URL.createObjectURL(b);
    });
  }

  private oublier(q: Image): void {
    URL.revokeObjectURL(this.apercus[q] ?? '');
    delete this.apercus[q];
  }

  private faire(action: Observable<ReglagesDocumentsDto>, titre: string, ensuite: (r: ReglagesDocumentsDto) => void): void {
    this.occupe = true;
    executer(action, (r) => {
      this.occupe = false;
      ensuite(r);
      Swal.fire({ icon: 'success', title: titre, timer: 1300, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}

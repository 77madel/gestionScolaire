import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService, EleveService, Role } from '@core';
import { environment } from '../../environments/environment';

interface Controle {
  valide: boolean;
  /** Le reste n'est donné qu'au personnel de l'école, connecté. */
  eleveId?: string;
  nom?: string;
  prenom?: string;
  photo?: boolean;
  classe?: string | null;
  anneeScolaire?: string;
  dateValidite?: string;
}

const PERSONNEL = [Role.ADMINISTRATEUR, Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE, Role.SURVEILLANCE, Role.ECONOME, Role.ENSEIGNANT];

/** Page ouverte par le QR code d'une carte d'élève : l'identité pour le personnel, « valide » ou non pour les autres (CRT-04). */
@Component({
  selector: 'app-controle-carte',
  imports: [DatePipe],
  templateUrl: './controle-carte.component.html',
  styleUrl: './controle-carte.component.scss',
})
export class ControleCarteComponent implements OnInit, OnDestroy {
  controle: Controle | null = null;
  photo: string | null = null;
  erreur = '';
  readonly personnel: boolean;

  constructor(private http: HttpClient, private route: ActivatedRoute, private eleves: EleveService, authentification: AuthService) {
    const role = authentification.sessionValue?.role;
    this.personnel = !!role && PERSONNEL.includes(role);
  }

  ngOnInit(): void {
    const code = encodeURIComponent(this.route.snapshot.paramMap.get('code') as string);
    this.http.get<Controle>(`${environment.apiUrl}/${this.personnel ? 'cartes-eleves/controle' : 'public/cartes-eleves'}/${code}`).subscribe({
      next: (c) => {
        this.controle = c;
        if (c.photo) {
          this.eleves.obtenirPhoto(c.eleveId as string).subscribe({ next: (b) => (this.photo = URL.createObjectURL(b)), error: () => undefined });
        }
      },
      error: (e: Error) => {
        if ((e.cause as HttpErrorResponse | undefined)?.status === 404) this.controle = { valide: false };
        else this.erreur = e.message;
      },
    });
  }

  ngOnDestroy(): void {
    if (this.photo) URL.revokeObjectURL(this.photo);
  }
}

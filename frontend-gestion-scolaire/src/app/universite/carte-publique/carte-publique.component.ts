import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { environment } from '../../../environments/environment';

export type EtatControle = 'VALABLE' | 'PERDUE' | 'REMPLACEE' | 'ANNULEE' | 'SORTI' | 'SUSPENDU' | 'EXPIREE';

export interface ControleDto {
  etat: EtatControle;
  universite: string;
  matricule: string;
  nom: string;
  prenom: string;
  formation: string;
  niveau: number;
  annee: string;
  finValidite: string;
}

const REFUS: Record<Exclude<EtatControle, 'VALABLE'>, string> = {
  PERDUE: 'Cette carte a été déclarée perdue.',
  REMPLACEE: 'Cette carte a été remplacée par une plus récente.',
  ANNULEE: "Cette carte a été annulée par l'université.",
  SORTI: "Cette personne n'est plus étudiante ici.",
  SUSPENDU: 'Les études de cette personne sont suspendues.',
  EXPIREE: "L'année de cette carte est terminée.",
};

/** Page ouverte par le QR code d'une carte : l'état réel de l'inscription, sans compte (EF-DOS-03). */
@Component({
  selector: 'app-carte-publique',
  imports: [DatePipe],
  templateUrl: './carte-publique.component.html',
  styleUrls: ['../universite.scss', '../candidature-en-ligne/candidature-en-ligne.component.scss'],
})
export class CartePubliqueComponent implements OnInit {
  controle: ControleDto | null = null;
  erreur = '';

  constructor(private http: HttpClient, private route: ActivatedRoute) {}

  ngOnInit(): void {
    const code = this.route.snapshot.paramMap.get('code') as string;
    this.http.get<ControleDto>(`${environment.apiUrl}/public/cartes/${encodeURIComponent(code)}`).subscribe({
      next: (c) => (this.controle = c),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get refus(): string {
    return !this.controle || this.controle.etat === 'VALABLE' ? '' : REFUS[this.controle.etat];
  }
}

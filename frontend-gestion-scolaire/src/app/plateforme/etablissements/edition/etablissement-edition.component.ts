import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EtablissementDto, EtablissementService, LIBELLES_PROFIL, PROFILS, ProfilEtablissement } from '@core';
import { Observable, of, switchMap } from 'rxjs';
import Swal from 'sweetalert2';

/**
 * Modification d'un établissement déjà inscrit, depuis la plateforme (SUPER_ADMIN) : identité
 * (nom, coordonnées) et profil. Le reste de la configuration (carte, bulletin...) appartient à
 * l'administrateur de l'établissement et est renvoyé tel qu'il a été chargé, sans être modifié.
 */
@Component({
  selector: 'app-etablissement-edition',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './etablissement-edition.component.html',
})
export class EtablissementEditionComponent implements OnInit {
  form: UntypedFormGroup;
  chargement = true;
  enregistrement = false;
  erreur = '';
  readonly profils = PROFILS;
  readonly libellesProfil = LIBELLES_PROFIL;

  private id = '';
  private etablissement: EtablissementDto | null = null;
  private profilInitial: ProfilEtablissement | null = null;

  constructor(
    private fb: UntypedFormBuilder,
    private etablissementService: EtablissementService,
    private route: ActivatedRoute,
    private router: Router
  ) {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      adresse: [''],
      telephone: [''],
      email: ['', Validators.email],
      profil: [null, Validators.required],
    });
  }

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') ?? '';
    const profilDemande = this.route.snapshot.queryParamMap.get('profil') as ProfilEtablissement | null;
    this.etablissementService.trouverPourPlateforme(this.id).subscribe({
      next: (etablissement) => {
        this.etablissement = etablissement;
        // Le profil ne fait pas partie d'EtablissementDto : il vient de la liste (paramètre d'URL).
        this.profilInitial = profilDemande;
        this.form.patchValue({
          nom: etablissement.nom,
          adresse: etablissement.adresse ?? '',
          telephone: etablissement.telephone ?? '',
          email: etablissement.email ?? '',
          profil: profilDemande,
        });
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err?.message || "Impossible de charger l'établissement.";
        this.chargement = false;
      },
    });
  }

  enregistrer(): void {
    if (!this.etablissement) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const v = this.form.value;
    const dto: EtablissementDto = {
      ...this.etablissement,
      nom: v.nom,
      adresse: v.adresse || null,
      telephone: v.telephone || null,
      email: v.email || null,
    };
    const changementProfil$: Observable<unknown> =
      v.profil && v.profil !== this.profilInitial ? this.etablissementService.changerProfil(this.id, v.profil) : of(null);

    // Le profil d'abord : s'il est refusé (élèves déjà inscrits), rien n'est enregistré.
    changementProfil$.pipe(switchMap(() => this.etablissementService.update(this.id, dto))).subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Établissement modifié', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/plateforme/etablissements']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}

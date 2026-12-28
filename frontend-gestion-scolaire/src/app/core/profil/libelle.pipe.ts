import { Pipe, PipeTransform } from '@angular/core';
import { ProfilService } from '../service/profil.service';
import { CleLibelle } from '../models/api/profil.model';

/**
 * Libellé qui dépend du profil : `{{ 'eleves' | libelle }}` donne "élèves" dans un lycée et
 * "étudiants" dans une université. Impur pour suivre le chargement du profil.
 */
@Pipe({ name: 'libelle', standalone: true, pure: false })
export class LibellePipe implements PipeTransform {
  constructor(private readonly profilService: ProfilService) {}

  transform(cle: CleLibelle, majuscule = false): string {
    const texte = this.profilService.libelle(cle);
    return majuscule ? texte.charAt(0).toUpperCase() + texte.slice(1) : texte;
  }
}

import { ProfilEtablissement } from '../models/api/profil.model';

/** Exemples affichés dans les champs de saisie : ils doivent parler le langage du profil. */
export interface ExemplesSaisie {
  classe: string;
  formationsAide: string;
  formationTitre: string;
  formationDescription: string;
  pointFortTitre: string;
  chiffresClesAide: string;
  chiffreCleLibelle: string;
}

export const EXEMPLES_PAR_PROFIL: Record<ProfilEtablissement, ExemplesSaisie> = {
  FONDAMENTAL: {
    classe: 'Ex. 7e A',
    formationsAide: 'Les cycles mis en avant sur votre site (ex. 1er cycle, 2nd cycle), avec une courte description.',
    formationTitre: 'Ex. Second cycle du fondamental',
    formationDescription: 'Ex. Nous accompagnons nos élèves de la 7e à la 9e année jusqu’au DEF.',
    pointFortTitre: 'Ex. Un suivi attentif de chaque élève',
    chiffresClesAide: 'Les statistiques de la bande bleue, avec un compteur animé (ex. 450+ élèves, 94 % de réussite au DEF).',
    chiffreCleLibelle: 'Ex. Élèves',
  },
  SECONDAIRE: {
    classe: 'Ex. 10e A',
    formationsAide: 'Les séries mises en avant sur votre site (ex. sciences exactes, lettres), avec une courte description.',
    formationTitre: 'Ex. Terminale sciences exactes',
    formationDescription: 'Ex. Nous préparons nos élèves au baccalauréat avec des travaux pratiques chaque semaine.',
    pointFortTitre: 'Ex. Un encadrement exigeant jusqu’au BAC',
    chiffresClesAide: 'Les statistiques de la bande bleue, avec un compteur animé (ex. 600+ élèves, 92 % de réussite au BAC).',
    chiffreCleLibelle: 'Ex. Élèves',
  },
  FONDAMENTAL_SECONDAIRE: {
    classe: 'Ex. 7e A ou 10e A',
    formationsAide: 'Les cycles mis en avant sur votre site (ex. fondamental, lycée), avec une courte description.',
    formationTitre: 'Ex. Lycée',
    formationDescription: 'Ex. De la 10e à la Terminale, nous préparons nos élèves au baccalauréat.',
    pointFortTitre: 'Ex. Un parcours suivi de la 1re année au BAC',
    chiffresClesAide: 'Les statistiques de la bande bleue, avec un compteur animé (ex. 900+ élèves, 93 % de réussite au DEF).',
    chiffreCleLibelle: 'Ex. Élèves',
  },
  UNIVERSITE: {
    classe: 'Ex. L1-A',
    formationsAide: 'Les formations mises en avant sur votre site (ex. DUT, Licence, Master), avec une courte description.',
    formationTitre: 'Ex. Licence',
    formationDescription: 'Ex. Nous initions les étudiants à l’approche et à l’échange interdisciplinaire.',
    pointFortTitre: 'Ex. Une expérience universitaire exemplaire',
    chiffresClesAide: 'Les statistiques de la bande bleue, avec un compteur animé (ex. 1200+ étudiants, 94 % de réussite).',
    chiffreCleLibelle: 'Ex. Étudiants',
  },
};

/** Tant que le profil n'est pas connu : exemples scolaires, jamais universitaires. */
export const EXEMPLES_PAR_DEFAUT: ExemplesSaisie = EXEMPLES_PAR_PROFIL.FONDAMENTAL_SECONDAIRE;

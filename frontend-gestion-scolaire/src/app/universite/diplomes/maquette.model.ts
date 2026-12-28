import { FondDto, MaquetteDto, TypeDocument, ZoneDto } from './diplomes.model';

/** Ce que l'écran montre à la place des mots ; le même étudiant inventé que l'exemple du serveur. */
const EXEMPLES: Record<string, string> = {
  nom: 'Diallo', prenom: 'Awa', ne: 'née', date_naissance: '06/05/2004', lieu_naissance: 'Bamako', matricule: 'EXEMPLE', diplome: 'Licence', formation: 'Licence en informatique',
  domaine: 'Sciences et technologies', mention_formation: 'Informatique', specialite: 'Génie logiciel', mention: 'Bien', moyenne: '14,20', credits: '180', annee: '2025-2026',
  date_obtention: '15/07/2026', universite: 'Notre université', numero: 'SPÉCIMEN', code: 'XXXX-XXXX-XXXX', verification: 'site de vérification', date_edition: '20/07/2026',
  signataire: 'Nom du signataire', fonction: 'Sa fonction', second_signataire: 'Second signataire', seconde_fonction: 'Sa fonction', duplicata: 'DUPLICATA du document …',
};

export const FAMILLES: Record<ZoneDto['police'], string> = {
  TIMES: '"Times New Roman", "Liberation Serif", serif',
  HELVETICA: 'Arial, "Liberation Sans", Helvetica, sans-serif',
  COURIER: '"Courier New", "Liberation Mono", monospace',
};

export function remplirExemple(texte: string): string {
  return texte.replace(/\{([^{}]*)}/g, (mot, nom: string) => EXEMPLES[nom] ?? mot);
}

export function nouvelleZone(texte: string, x: number, y: number, largeur: number, reste: Partial<ZoneDto> = {}): ZoneDto {
  return { qr: false, signature: 0, texte, x: arrondi(x), y: arrondi(y), largeur: arrondi(largeur), taille: 14, police: 'TIMES', gras: false, italique: false, couleur: '#000000', alignement: 'CENTRE', uneLigne: false, ...reste };
}

/** Un premier placement, à ajuster sur le dessin de l'université. */
export function zonesDeDepart(type: TypeDocument, fond: FondDto): ZoneDto[] {
  const l = fond.largeur;
  const h = fond.hauteur;
  const ligne = (texte: string, part: number, reste: Partial<ZoneDto> = {}) => nouvelleZone(texte, l * 0.15, h * part, l * 0.7, reste);
  const nom = ligne('{prenom} {nom}', type === 'DIPLOME' ? 0.48 : 0.36, { taille: 22, gras: true, uneLigne: true });
  const naissance = ligne('{ne} le {date_naissance} à {lieu_naissance}', type === 'DIPLOME' ? 0.55 : 0.42);
  const diplome = ligne('{diplome}', type === 'DIPLOME' ? 0.36 : 0.5, { taille: 22, gras: true, uneLigne: true });
  const formation = ligne('{formation}', type === 'DIPLOME' ? 0.43 : 0.56);
  const cote = 25;
  return [nom, naissance, diplome, formation,
    ligne('Année académique {annee}\nMention : {mention}', 0.62),
    nouvelleZone('Fait le {date_edition}\n{fonction}', l * 0.55, h * 0.73, l * 0.35, { taille: 12 }),
    nouvelleZone('{signataire}', l * 0.55, h * 0.87, l * 0.35, { taille: 12, gras: true }),
    { ...nouvelleZone('', l * 0.08, h * 0.85 - cote, cote), qr: true },
    nouvelleZone('N° {numero}\nCode : {code}\n{verification}', l * 0.08, h * 0.86, l * 0.4, { taille: 8, police: 'HELVETICA', alignement: 'GAUCHE' })];
}

/** Hauteur du cadre d'une signature, en part de sa largeur ; la même que sur le PDF. */
export const HAUTEUR_SIGNATURE = 0.4;

/** Donne une place à chaque signature importée, juste au-dessus du nom du signataire, et retire les places devenues inutiles. */
export function placerSignatures(maquette: MaquetteDto, signatures: [string | null, string | null]): void {
  const fond = maquette.fond;
  if (!fond) return;
  signatures.forEach((id, i) => {
    const rang = (i + 1) as 1 | 2;
    const place = maquette.zones.find((z) => z.signature === rang);
    if (id && !place) {
      // Le placement de départ ne prévoit qu'un signataire : le second arrive avec son nom et sa fonction.
      if (rang === 2 && !maquette.zones.some((z) => z.texte?.includes('{second_signataire}'))) {
        maquette.zones.push(nouvelleZone('{seconde_fonction}', fond.largeur * 0.28, fond.hauteur * 0.755, fond.largeur * 0.25, { taille: 12 }),
          nouvelleZone('{second_signataire}', fond.largeur * 0.28, fond.hauteur * 0.87, fond.largeur * 0.25, { taille: 12, gras: true }));
      }
      const nom = maquette.zones.find((z) => z.texte?.includes(rang === 1 ? '{signataire}' : '{second_signataire}'));
      const largeur = 45;
      const x = nom ? nom.x + (nom.largeur - largeur) / 2 : fond.largeur * 0.65;
      const y = nom ? nom.y - largeur * HAUTEUR_SIGNATURE - 1 : fond.hauteur * 0.75;
      maquette.zones.push(contenir({ ...nouvelleZone('', x, y, largeur), signature: rang }, fond));
    } else if (!id && place) {
      maquette.zones = maquette.zones.filter((z) => z !== place);
    }
  });
}

/** Garde les réglages quand l'université change de dessin : les places suivent la nouvelle feuille. */
export function changerFond(maquette: MaquetteDto, fond: FondDto): MaquetteDto {
  const avant = maquette.fond ?? fond;
  const rx = fond.largeur / avant.largeur;
  const ry = fond.hauteur / avant.hauteur;
  return {
    ...maquette, fondId: fond.id, fond,
    zones: maquette.zones.map((z) => contenir({ ...z, x: z.x * rx, y: z.y * ry, largeur: z.qr || z.signature ? z.largeur : z.largeur * rx }, fond)),
  };
}

/** Ramène une zone dans la feuille. */
export function contenir(z: ZoneDto, fond: FondDto): ZoneDto {
  const largeur = borner(z.largeur, z.qr ? 15 : 5, z.qr ? Math.min(fond.largeur, fond.hauteur) : fond.largeur);
  const hauteur = z.qr ? largeur : z.signature ? largeur * HAUTEUR_SIGNATURE : (z.taille * 25.4) / 72;
  return { ...z, largeur: arrondi(largeur), x: arrondi(borner(z.x, 0, fond.largeur - largeur)), y: arrondi(borner(z.y, 0, fond.hauteur - hauteur)) };
}

/** Colle au milieu de la feuille quand on s'en approche. */
export function aimanter(x: number, largeur: number, feuille: number): number {
  const milieu = (feuille - largeur) / 2;
  return Math.abs(x - milieu) < 1.5 ? milieu : x;
}

function borner(valeur: number, min: number, max: number): number {
  return Math.max(min, Math.min(Math.max(min, max), Number(valeur) || 0));
}

function arrondi(valeur: number): number {
  return Math.round(valeur * 10) / 10;
}

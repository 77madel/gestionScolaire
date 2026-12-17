export interface CampusDto {
  id: string;
  nom: string;
  adresse: string | null;
  telephone: string | null;
  lienGoogleMaps: string | null;
  ordre: number;
}

export interface ChiffreCleVitrineDto {
  id: string;
  libelle: string;
  valeur: number;
  suffixe: string | null;
  icone: string | null;
  ordre: number;
}

export interface MembreEquipeVitrineDto {
  id: string;
  nom: string;
  fonction: string;
  photo: string | null;
  ordre: number;
}

export interface TemoignageVitrineDto {
  id: string;
  nom: string;
  promotion: string | null;
  citation: string;
  photo: string | null;
  ordre: number;
}

export interface PartenaireVitrineDto {
  id: string;
  nom: string;
  logo: string | null;
  lienSiteWeb: string | null;
  ordre: number;
}

export interface FormationVitrineDto {
  id: string;
  titre: string;
  description: string | null;
  ordre: number;
}

/** Point fort de la section "Pourquoi nous choisir ?". */
export interface AtoutVitrineDto {
  id: string;
  titre: string;
  description: string | null;
  ordre: number;
}

/** Photo du diaporama du bandeau d'accueil ; chemin sert de clé de cache (?v=). */
export interface PhotoAccueilVitrineDto {
  id: string;
  chemin: string;
  ordre: number;
}

/** Emplacements des photos du site - cf. EmplacementImageVitrine (backend). */
export type EmplacementImageVitrine = 'hero' | 'a-propos-1' | 'a-propos-2' | 'cta';

/** Vue agrégée en lecture publique (sans authentification) de GET /api/public/vitrine/{id} - cf.
 * VitrinePubliqueController (backend) et VitrinePubliqueService (frontend). */
export interface VitrinePubliqueDto {
  etablissementId: string;
  nom: string;
  logo: string | null;
  adresse: string | null;
  telephone: string | null;
  email: string | null;
  slogan: string | null;
  horaires: string | null;
  facebook: string | null;
  linkedin: string | null;
  x: string | null;
  instagram: string | null;
  whatsapp: string | null;
  campus: CampusDto[];
  chiffresCles: ChiffreCleVitrineDto[];
  equipe: MembreEquipeVitrineDto[];
  temoignages: TemoignageVitrineDto[];
  partenaires: PartenaireVitrineDto[];
  niveaux: string[];
  filieres: string[];
  heroTitre: string | null;
  heroAccroche: string | null;
  aPropos: string | null;
  couleurPrimaire: string | null;
  couleurAccent: string | null;
  imageHero: string | null;
  imageAPropos1: string | null;
  imageAPropos2: string | null;
  imageCta: string | null;
  formations: FormationVitrineDto[];
  atouts: AtoutVitrineDto[];
  photosAccueil: PhotoAccueilVitrineDto[];
}

import { ProfilEtablissement } from './profil.model';

export interface EtablissementDto {
  id: string;
  nom: string;
  logo: string | null;
  adresse: string | null;
  telephone: string | null;
  email: string | null;
  cachet: string | null;
  anneeScolaireActiveId: string | null;
  carteCouleurPrimaire: string;
  carteCouleurSecondaire: string;
  carteTitre: string;
  cartePiedDePage: string;
  carteAfficherPhoto: boolean;
  carteAfficherQrCode: boolean;
  /** Moyenne générale minimale (/20) pour proposer un passage en fin d'année - cf. INS-09. */
  seuilPassage: number;
  /** De ce seuil (/20) au seuil de passage, le cas est laissé au conseil. */
  seuilExamenConseil: number;

  // --- Paramétrage du calcul des bulletins ---
  bulletinDecimalesMoyenne: number;
  bulletinAfficherRang: boolean;
  bulletinAfficherAssiduite: boolean;
  bulletinSeuilFelicitations: number | null;
  bulletinSeuilEncouragements: number | null;
  bulletinSeuilAvertissement: number | null;

  /** Poids de la note de classe et de la composition dans la moyenne d'une matière, 2nd cycle et lycée. */
  bulletinCoefDevoir: number;
  bulletinCoefExamen: number;
  /** Les mêmes poids au 1er cycle du fondamental. */
  bulletinCoefClasseCycle1: number;
  bulletinCoefCompositionCycle1: number;
  /** Poids de la note de conduite dans la moyenne générale (0 = ne compte pas). */
  bulletinCoefConduite: number;
  /** Note de conduite de départ (/20) avant pénalités. */
  bulletinConduiteNoteBase: number;
  /** Pénalité retirée par absence non justifiée ou incident disciplinaire sur la période. */
  bulletinConduitePenalite: number;

  /** Chemin de stockage du PDF de maquette chargé par l'établissement (null = mise en page générique). */
  bulletinMaquettePdf: string | null;
  /** JSON sérialisé (MaquetteBulletinConfig côté backend) des positions de chaque champ sur la maquette. */
  bulletinMaquettePositions: string | null;

  /** Nombre d'absences non justifiées sur une période à partir duquel une alerte est levée pour un élève - cf. ABS-05. */
  seuilAlerteAbsencesNonJustifiees: number;
  /** Nombre de retards non justifiés sur une période à partir duquel une alerte est levée pour un élève - cf. ABS-05. */
  seuilAlerteRetardsNonJustifies: number;
  delaiInactiviteMinutes?: number;

  /**
   * Modèle de lettre d'avertissement pour absences répétées (null = modèle générique par défaut).
   * Placeholders disponibles : {eleve}, {classe}, {absencesNonJustifiees}, {retardsNonJustifies}, {debut}, {fin} - cf. ABS-08.
   */
  lettreAvertissementModele: string | null;

  // --- Contenu du site vitrine public (ADMIN+SECRETARIAT, cf. VitrineConfigDto) ---
  vitrineSlogan: string | null;
  vitrineHoraires: string | null;
  vitrineFacebook: string | null;
  vitrineLinkedin: string | null;
  vitrineX: string | null;
  vitrineInstagram: string | null;
  vitrineWhatsapp: string | null;
  vitrineActive: boolean;
  vitrineHeroTitre: string | null;
  vitrineHeroAccroche: string | null;
  vitrineAPropos: string | null;
  vitrineCouleurPrimaire: string | null;
  vitrineCouleurAccent: string | null;
  /** Chemins des photos du site (null = aucune) - envoi via VitrineService.uploaderImage. */
  vitrineImageHero: string | null;
  vitrineImageAPropos1: string | null;
  vitrineImageAPropos2: string | null;
  vitrineImageCta: string | null;
}

/** Payload de PUT /api/etablissement/{id}/vitrine - ADMIN+SECRETARIAT, cf. EtablissementService.mettreAJourVitrine. */
export interface VitrineConfigDto {
  slogan: string | null;
  horaires: string | null;
  facebook: string | null;
  linkedin: string | null;
  x: string | null;
  instagram: string | null;
  whatsapp: string | null;
  active: boolean;
  heroTitre: string | null;
  heroAccroche: string | null;
  aPropos: string | null;
  couleurPrimaire: string | null;
  couleurAccent: string | null;
}

/** Position (en points PDF, origine en bas à gauche) d'un champ écrit par-dessus la maquette du bulletin. */
export interface PositionChampMaquette {
  x: number;
  y: number;
  taille: number;
}

/** Positionnement du tableau des matières : une ligne par matière, colonnes alignées sur les X donnés. */
export interface PositionTableauMaquette {
  x: number;
  yDepart: number;
  hauteurLigne: number;
  colMoyenneX: number;
  colCoefficientX: number;
  colAppreciationX: number;
}

/** Vue plateforme (écran SUPER_ADMIN) : un établissement parmi tous, sans son détail de configuration. */
export interface EtablissementResumeDto {
  id: string;
  nom: string;
  profil: ProfilEtablissement;
  statutActif: boolean;
  dateCreation: string;
  nombreUtilisateurs: number;
}

/** Annuaire minimal (id + nom), accessible à tout ADMINISTRATEUR - cf. EtablissementService.annuaire. */
export interface EtablissementAnnuaireDto {
  id: string;
  nom: string;
}

/** Premier compte administrateur créé en même temps qu'un nouvel établissement. */
export interface PremierAdminDto {
  nom: string;
  prenom: string;
  login: string;
  email: string;
  telephone: string | null;
}

/** Payload de POST /api/etablissement/creer-avec-admin (réservé SUPER_ADMIN). */
export interface EtablissementCreationDto {
  etablissement: { nom: string };
  /** Obligatoire, verrouillé dès la première inscription. */
  profil: ProfilEtablissement;
  premierAdmin: PremierAdminDto;
}

/** Miroir de com.gestionscolaire.pdf.MaquetteBulletinConfig (backend) - sérialisé en JSON. */
export interface MaquetteBulletinConfig {
  eleveNomPrenom?: PositionChampMaquette | null;
  eleveMatricule?: PositionChampMaquette | null;
  classe?: PositionChampMaquette | null;
  periode?: PositionChampMaquette | null;
  tableMatieres?: PositionTableauMaquette | null;
  moyenneGenerale?: PositionChampMaquette | null;
  rang?: PositionChampMaquette | null;
  tauxAssiduite?: PositionChampMaquette | null;
  noteConduite?: PositionChampMaquette | null;
  decisionConseil?: PositionChampMaquette | null;
  appreciationGenerale?: PositionChampMaquette | null;
}

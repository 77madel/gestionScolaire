export type CanalFamille = 'WHATSAPP' | 'SMS' | 'VOCAL' | 'EMAIL' | 'PAPIER';

export const CANAUX_FAMILLE: Record<CanalFamille, string> = {
  SMS: 'SMS',
  WHATSAPP: 'WhatsApp',
  VOCAL: 'Appel ou message vocal',
  EMAIL: 'E-mail',
  PAPIER: 'Papier',
};

export const LANGUES_FAMILLE = ['Français', 'Bambara', 'Soninké', 'Peul', 'Songhaï', 'Dogon', 'Sénoufo', 'Bobo', 'Tamasheq', 'Arabe'];

/** Parent déjà enregistré, proposé pour un autre enfant de la famille. */
export interface ParentConnuDto {
  id: string;
  nom: string;
  prenom: string;
  telephone: string;
  email: string | null;
  adresse: string | null;
  numeroWhatsapp: string | null;
  canalPrefere: CanalFamille;
  langue: string;
  enfants: string[];
}

/** Un responsable vu depuis l'un de ses enfants : id est celui du lien, personneId celui du parent. */
export interface TuteurDto {
  id: string;
  eleveId: string;
  nom: string;
  prenom: string;
  lienParente: string;
  telephone: string;
  email: string | null;
  adresse: string | null;
  tuteurPrincipal: boolean;
  /** Informations de l'élève rattaché (toujours renvoyées par le backend). */
  eleveNomComplet: string;
  eleveMatricule: string;
  /** Non nul si un compte de connexion (rôle PARENT) a été créé pour ce tuteur - jamais envoyé par le client. */
  utilisateurId: string | null;
  personneId?: string | null;
  numeroWhatsapp?: string | null;
  canalPrefere?: CanalFamille | null;
  langue?: string | null;
  recoitBulletin?: boolean;
  recoitAlertes?: boolean;
  responsablePaiement?: boolean;
  /** Ses autres enfants dans l'école. */
  autresEnfants?: string[] | null;
}

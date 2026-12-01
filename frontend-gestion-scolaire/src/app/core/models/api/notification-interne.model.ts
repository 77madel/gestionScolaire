/** Type d'une carte du fil d'actualité - cf. NotificationInterne côté backend. */
export enum TypeNotificationInterne {
  ABSENCE = 'ABSENCE',
  NOTE = 'NOTE',
  BULLETIN = 'BULLETIN',
  DEVOIR = 'DEVOIR',
  INFO = 'INFO',
}

/** Carte affichée dans "Mes notifications" (fil d'actualité élève/parent). */
export interface NotificationInterneDto {
  id: string;
  type: TypeNotificationInterne;
  titre: string;
  message: string;
  lienCible: string | null;
  referenceId: string | null;
  lue: boolean;
  dateCreation: string;
}

import { CanalNotification, TypeNotification } from './enums';

export interface NotificationDto {
  id: string;
  destinataireId: string;
  type: TypeNotification;
  canal: CanalNotification;
  contenu: string;
  dateEnvoi: string;
  statutRemise: string;
}

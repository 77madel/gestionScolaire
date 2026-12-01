/**
 * Reflète la sérialisation JSON de org.springframework.data.domain.Page côté backend.
 * Toutes les listes paginées de l'API (élèves, classes, absences, etc.) renvoient cette forme.
 */
export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number; // page courante (0-based)
  size: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

import { Role } from '../../core/models/api/enums';
import { lisible, nomRole } from './securite.model';

describe('Sécurité de l’université', () => {
  it('écrit les actions du journal en français', () => {
    expect(lisible('REGLAGE_SECURITE')).toBe('Réglage sécurité');
    expect(lisible('InscriptionUniversitaire')).toBe('Inscription universitaire');
    expect(lisible('ACCES_REFUSE')).toBe('Accès refusé');
    expect(lisible('PUBLICATION_PV')).toBe('Publication PV');
  });

  it('nomme les rôles comme à l’université', () => {
    expect(nomRole(Role.ELEVE)).toBe('Étudiant');
  });
});

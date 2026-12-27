import { Role } from '../../core/models/api/enums';
import { menuUniversite } from '../menu-universite';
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

  it('n’est dans le menu que pour la direction', () => {
    const voit = (role: Role) => ['/universite/securite', '/universite/sessions', '/universite/journal'].filter((p) => menuUniversite(role).some((m) => m.path === p)).length;
    expect(voit(Role.ADMINISTRATEUR)).toBe(3);
    expect(voit(Role.SECRETARIAT)).toBe(0);
    expect(voit(Role.RESPONSABLE_PEDAGOGIQUE)).toBe(0);
  });
});

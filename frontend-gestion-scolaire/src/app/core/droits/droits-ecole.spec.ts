import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, UrlTree } from '@angular/router';
import { Observable, firstValueFrom, isObservable, of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { RoleGuard } from '../guard/role.guard';
import { Role } from '../models/api/enums';
import { AuthService } from '../service/auth.service';
import { ProfilService } from '../service/profil.service';
import { DroitEcole, DroitEcoleDto, basculerDroit } from './droits-ecole.model';
import { DroitsEcoleService } from './droits-ecole.service';

describe("Droits d'une école", () => {
  const tous: DroitEcoleDto[] = [
    { code: 'ELEVES_LISTE', libelle: '', suppose: [] },
    { code: 'ELEVES_DOSSIER', libelle: '', suppose: ['ELEVES_LISTE'] },
    { code: 'INSCRIRE', libelle: '', suppose: ['ELEVES_DOSSIER'] },
  ];

  it('coche ce que le droit suppose, et décoche ce qui ne sert à rien sans lui', () => {
    const coches = basculerDroit(new Set<DroitEcole>(), 'INSCRIRE', tous);
    expect([...coches].sort()).toEqual(['ELEVES_DOSSIER', 'ELEVES_LISTE', 'INSCRIRE']);
    expect(basculerDroit(coches, 'ELEVES_LISTE', tous).size).toBe(0);
  });

  /** Ouvre un compte de ce rôle ; droits null pour une université, qui ne les demande pas. */
  async function connecter(role: Role, droits: DroitEcole[] | null): Promise<void> {
    localStorage.setItem('gs_session', JSON.stringify({ token: 't', refreshToken: 'r', userId: 'u', login: 'l', role }));
    TestBed.configureTestingModule({ providers: providersDeTest });
    const http = TestBed.inject(HttpTestingController);
    const lus = firstValueFrom(TestBed.inject(DroitsEcoleService).charger());
    http.expectOne((r) => r.url.endsWith('/etablissement/profil')).flush({ modulesActifs: droits ? [] : ['LMD'], libelles: {} });
    if (droits) http.expectOne((r) => r.url.endsWith('/droits/moi')).flush(droits);
    await lus;
    http.verify();
  }

  async function entre(roles: Role[], droits: DroitEcole[]): Promise<boolean> {
    const reponse = TestBed.inject(RoleGuard).canActivate({ data: { roles, droits } } as unknown as ActivatedRouteSnapshot);
    const resultat = await firstValueFrom(isObservable(reponse) ? (reponse as Observable<boolean | UrlTree>) : of(reponse));
    return resultat === true;
  }

  afterEach(() => localStorage.clear());

  it("suit les droits et non le rôle : l'économe entre dans les dépenses, le secrétariat n'y entre plus", async () => {
    await connecter(Role.ECONOME, ['DEPENSES']);
    expect(await entre([Role.ADMINISTRATEUR, Role.SECRETARIAT], ['DEPENSES'])).toBeTrue();
    expect(await entre([Role.ADMINISTRATEUR, Role.SECRETARIAT], ['INSCRIRE'])).toBeFalse();
    expect(await entre([Role.ADMINISTRATEUR, Role.SECRETARIAT], [])).toBeFalse();
  });

  it("laisse à l'enseignant ses notes et ses appels, et y ajoute ce qu'on lui ouvre", async () => {
    await connecter(Role.ENSEIGNANT, ['CARTES_VOIR']);
    expect(await entre([Role.ENSEIGNANT], ['NOTES_GERER'])).toBeTrue();
    expect(await entre([Role.ADMINISTRATEUR], ['CARTES_VOIR'])).toBeTrue();
    expect(await entre([Role.ENSEIGNANT], ['ELEVES_DOSSIER'])).toBeFalse();
    expect(TestBed.inject(DroitsEcoleService).ouvert('NOTES_GERER')).toBeFalse();
  });

  it("ne change rien dans une université : le rôle décide", async () => {
    await connecter(Role.SECRETARIAT, null);
    expect(await entre([Role.SECRETARIAT], ['DEPENSES'])).toBeTrue();
    expect(await entre([Role.ADMINISTRATEUR], ['DEPENSES'])).toBeFalse();
  });

  it('montre le nom du rôle que la direction a créé', async () => {
    await connecter(Role.SECRETARIAT, ['DEPENSES']);
    const profil = TestBed.inject(ProfilService);
    expect(profil.nomDeMonRole()).toBe('Secrétariat');
    TestBed.inject(AuthService).sessionValue!.nomRole = 'Caissier';
    expect(profil.nomDeMonRole()).toBe('Caissier');
  });
});

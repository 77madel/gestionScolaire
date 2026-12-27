import { providersDeTest } from '../../../testing/providers-de-test';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute } from '@angular/router';
import { SigninComponent } from './signin.component';

describe('SigninComponent', () => {
  let component: SigninComponent;
  let fixture: ComponentFixture<SigninComponent>;
  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [SigninComponent, HttpClientTestingModule],
      providers: [
        ...providersDeTest,
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParams: {} } },
        },
      ],
    }).compileComponents();
  }));
  beforeEach(() => {
    fixture = TestBed.createComponent(SigninComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });
  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('demande le code quand le serveur le réclame, et garde le QR code après un code faux', () => {
    const http = TestBed.inject(HttpTestingController);
    const envoyer = () => {
      component.onSubmit();
      return http.expectOne((r) => r.url.endsWith('/auth/login'));
    };
    component.loginForm.patchValue({ username: 'direction', password: 'secret' });
    let requete = envoyer();
    expect(requete.request.body.code).toBeUndefined();
    requete.flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(component.etape).toBeNull();

    component['demanderCode']({ etape: 'ENROLEMENT', message: 'À relier', qr: 'AAAA', cle: 'ABCDEFGH', codesSecours: ['AAAA-BBBB-CCCC'] });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.auth-qr')).not.toBeNull();
    expect(component.cleLisible).toBe('ABCD EFGH');
    component.onSubmit();
    expect(component.error).toBe('Saisissez le code.');

    component.loginForm.patchValue({ code: ' 123456 ' });
    requete = envoyer();
    expect(requete.request.body.code).toBe('123456');
    component['demanderCode']({ etape: 'ENROLEMENT', message: 'Code faux', qr: null, cle: null, codesSecours: null });
    expect(component.etape?.qr).toBe('AAAA');
    expect(component.error).toBe('Code faux');
    component.recommencer();
    expect(component.etape).toBeNull();
  });
});

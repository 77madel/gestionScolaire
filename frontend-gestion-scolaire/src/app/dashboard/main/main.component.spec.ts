import { providersDeTest } from '../../../testing/providers-de-test';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';
import { HttpClientTestingModule } from '@angular/common/http/testing';
import { MainComponent } from './main.component';

describe('MainComponent', () => {
  let component: MainComponent;
  let fixture: ComponentFixture<MainComponent>;
  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      providers: providersDeTest,
      imports: [MainComponent, HttpClientTestingModule]
    }).compileComponents();
  }));
  beforeEach(() => {
    fixture = TestBed.createComponent(MainComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });
  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../app.routes';

import { PerimetreNav } from './perimetre-nav';

describe('PerimetreNav', () => {
  let component: PerimetreNav;
  let fixture: ComponentFixture<PerimetreNav>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PerimetreNav],
      providers: [provideRouter(routes)],
    }).compileComponents();

    fixture = TestBed.createComponent(PerimetreNav);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should link to the 6 accessible screens of the perimeter', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const hrefs = [...compiled.querySelectorAll('a')].map((a) => a.getAttribute('href'));
    expect(hrefs).toEqual(
      expect.arrayContaining([
        '/dons',
        '/affectations/decider',
        '/affectations/coordinateur',
        '/affectations/receptions',
        '/audit',
        '/indicateurs',
      ]),
    );
  });
});

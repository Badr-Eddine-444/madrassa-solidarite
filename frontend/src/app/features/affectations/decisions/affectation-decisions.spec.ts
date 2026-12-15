import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../../app.routes';

import { AffectationDecisions } from './affectation-decisions';

describe('AffectationDecisions', () => {
  let component: AffectationDecisions;
  let fixture: ComponentFixture<AffectationDecisions>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AffectationDecisions],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    fixture = TestBed.createComponent(AffectationDecisions);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

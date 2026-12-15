import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../../app.routes';

import { AffectationReceptions } from './affectation-receptions';

describe('AffectationReceptions', () => {
  let component: AffectationReceptions;
  let fixture: ComponentFixture<AffectationReceptions>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AffectationReceptions],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    fixture = TestBed.createComponent(AffectationReceptions);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

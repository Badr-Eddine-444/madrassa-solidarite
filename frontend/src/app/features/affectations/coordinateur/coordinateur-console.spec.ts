import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { CoordinateurConsole } from './coordinateur-console';

describe('CoordinateurConsole', () => {
  let component: CoordinateurConsole;
  let fixture: ComponentFixture<CoordinateurConsole>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CoordinateurConsole],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(CoordinateurConsole);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

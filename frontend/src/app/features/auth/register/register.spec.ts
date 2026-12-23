import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Register } from './register';

describe('Register', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Register],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
  });

  it('should create', () => {
    const fixture = TestBed.createComponent(Register);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('propose uniquement DONATEUR et REPRESENTANT à l’inscription publique', () => {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.page-header p')?.textContent?.trim()).toBe(
      'Créez un compte donateur ou représentant de structure bénéficiaire.'
    );

    const select = root.querySelector('#register-role') as HTMLSelectElement;
    const values = Array.from(select.options).map((opt) => opt.value);
    expect(values).toEqual(['DONATEUR', 'REPRESENTANT']);
    expect(values).not.toContain('COORDINATEUR');
    expect(values).not.toContain('ADMIN');
  });
});

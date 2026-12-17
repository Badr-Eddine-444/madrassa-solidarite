import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { RoleCode } from '../../../core/models/auth.models';
import { NotificationService } from '../../../shared/services/notification.service';

function matchPasswords(control: AbstractControl): ValidationErrors | null {
  const password = control.get('motDePasse')?.value;
  const confirm = control.get('confirmationMotDePasse')?.value;
  if (!password || !confirm) {
    return null;
  }
  return password === confirm ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.html',
  styleUrl: './register.scss',
})
export class Register {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);

  protected readonly loading = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly form = this.fb.nonNullable.group(
    {
      nom: ['', [Validators.required, Validators.maxLength(120)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(180)]],
      typeCompte: ['DONATEUR' as Extract<RoleCode, 'DONATEUR' | 'REPRESENTANT' | 'COORDINATEUR'>],
      motDePasse: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      confirmationMotDePasse: ['', [Validators.required]],
    },
    { validators: matchPasswords }
  );

  submit(): void {
    this.errorMessage.set('');
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const { nom, email, motDePasse, typeCompte } = this.form.getRawValue();
    this.loading.set(true);
    this.authService
      .inscription({
        nom,
        email,
        motDePasse,
        roles: [typeCompte],
      })
      .subscribe({
        next: () => {
          this.loading.set(false);
          this.notificationService.success('Compte créé avec succès.');
          const destination =
            typeCompte === 'REPRESENTANT'
              ? '/ma-structure'
              : typeCompte === 'COORDINATEUR'
                ? '/affectations/coordinateur'
                : '/besoins';
          this.router.navigate([destination]);
        },
        error: (err) => {
          this.loading.set(false);
          this.errorMessage.set(
            this.notificationService.extractErrorMessage(err, 'Impossible de créer le compte.')
          );
        },
      });
  }
}

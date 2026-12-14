import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { StructureBeneficiaire, Utilisateur } from '../../../core/models/auth.models';
import { StructureApiService } from '../../../core/services/api.services';
import { NotificationService } from '../../../shared/services/notification.service';

@Component({
  selector: 'app-profil',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './profil.html',
  styleUrl: './profil.scss',
})
export class Profil implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly structureApi = inject(StructureApiService);
  private readonly notificationService = inject(NotificationService);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly profil = signal<Utilisateur | null>(null);
  protected readonly structure = signal<StructureBeneficiaire | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(120)]],
    nouveauMotDePasse: ['', [Validators.minLength(8), Validators.maxLength(100)]],
  });

  ngOnInit(): void {
    this.chargerProfil();
  }

  chargerProfil(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.authService.getProfil().subscribe({
      next: (user) => {
        this.profil.set(user);
        this.form.patchValue({ nom: user.nom, nouveauMotDePasse: '' });
        this.loading.set(false);
        if (user.structureId) {
          this.structureApi.getStructure(user.structureId).subscribe({
            next: (s) => this.structure.set(s),
            error: () => this.structure.set(null),
          });
        } else {
          this.structure.set(null);
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(err, 'Impossible de charger votre profil.')
        );
      },
    });
  }

  enregistrer(): void {
    this.errorMessage.set('');
    const nomControl = this.form.controls.nom;
    const pwdControl = this.form.controls.nouveauMotDePasse;
    const newPassword = pwdControl.value.trim();

    if (nomControl.invalid) {
      nomControl.markAsTouched();
      return;
    }
    if (newPassword && newPassword.length < 8) {
      pwdControl.markAsTouched();
      this.errorMessage.set('Le nouveau mot de passe doit contenir au moins 8 caractères.');
      return;
    }

    this.saving.set(true);
    this.authService
      .updateProfil({
        nom: nomControl.value.trim(),
        nouveauMotDePasse: newPassword || null,
      })
      .subscribe({
        next: (updated) => {
          this.saving.set(false);
          this.profil.set(updated);
          this.form.patchValue({ nouveauMotDePasse: '' });
          this.notificationService.success('Profil mis à jour avec succès.');
        },
        error: (err) => {
          this.saving.set(false);
          this.errorMessage.set(
            this.notificationService.extractErrorMessage(err, 'Impossible de mettre à jour le profil.')
          );
        },
      });
  }

  structureBadgeClass(statut: string): string {
    switch (statut) {
      case 'VALIDEE':
        return 'badge badge-success';
      case 'EN_ATTENTE':
        return 'badge badge-warning';
      case 'REFUSEE':
      case 'SUSPENDUE':
        return 'badge badge-danger';
      default:
        return 'badge badge-neutral';
    }
  }
}

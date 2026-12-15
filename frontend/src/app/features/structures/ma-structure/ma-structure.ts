import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import { StructureBeneficiaire, TypeStructure } from '../../../core/models/auth.models';
import { StructureApiService } from '../../../core/services/api.services';
import { NotificationService } from '../../../shared/services/notification.service';

@Component({
  selector: 'app-ma-structure',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './ma-structure.html',
  styleUrl: './ma-structure.scss',
})
export class MaStructure implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly structureApi = inject(StructureApiService);
  private readonly notificationService = inject(NotificationService);

  protected readonly loading = signal(true);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly structure = signal<StructureBeneficiaire | null>(null);
  protected readonly justCreated = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(150)]],
    type: ['ECOLE' as TypeStructure, [Validators.required]],
    region: ['', [Validators.required, Validators.maxLength(100)]],
    ville: ['', [Validators.required, Validators.maxLength(100)]],
    contact: ['', [Validators.required, Validators.maxLength(150)]],
  });

  ngOnInit(): void {
    this.chargerStructure();
  }

  chargerStructure(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.authService.getProfil().subscribe({
      next: (user) => {
        if (!user.structureId) {
          this.structure.set(null);
          this.loading.set(false);
          return;
        }
        this.structureApi.getStructure(user.structureId).subscribe({
          next: (s) => {
            this.structure.set(s);
            this.loading.set(false);
          },
          error: (err) => {
            this.loading.set(false);
            this.errorMessage.set(
              this.notificationService.extractErrorMessage(
                err,
                'Impossible de charger les informations de votre structure.'
              )
            );
          },
        });
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(err, 'Impossible de vérifier votre compte.')
        );
      },
    });
  }

  soumettreDemande(): void {
    this.errorMessage.set('');
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.structureApi.creerStructure(this.form.getRawValue()).subscribe({
      next: (created) => {
        this.submitting.set(false);
        this.structure.set(created);
        this.justCreated.set(true);
        this.notificationService.success(
          'Demande de rattachement envoyée. Votre structure est en attente de validation.'
        );
        this.authService.getProfil().subscribe({ error: () => undefined });
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(
            err,
            'Impossible de créer la demande de structure.'
          )
        );
      },
    });
  }

  badgeClass(statut: string): string {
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

  statutLibelle(statut: string): string {
    switch (statut) {
      case 'EN_ATTENTE':
        return 'En attente de validation';
      case 'VALIDEE':
        return 'Validée';
      case 'REFUSEE':
        return 'Refusée';
      case 'SUSPENDUE':
        return 'Suspendue';
      default:
        return statut;
    }
  }
}

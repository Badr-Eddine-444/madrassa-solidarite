import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { StructureBeneficiaire } from '../../../core/models/auth.models';
import { StructureApiService } from '../../../core/services/api.services';
import { ConfirmDialog } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { NotificationService } from '../../../shared/services/notification.service';
import {
  Besoin,
  CategorieMateriel,
  CreateBesoinRequest,
  EtatCouverture,
  PrioriteBesoin,
  StatutBesoin,
} from '../besoin.models';
import { BesoinService } from '../besoin.service';

interface PendingBesoinAction {
  type: 'CLOTURER' | 'ANNULER';
  besoin: Besoin;
}

@Component({
  selector: 'app-mes-besoins',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, ConfirmDialog],
  templateUrl: './mes-besoins.html',
  styleUrl: './mes-besoins.scss',
})
export class MesBesoins implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly structureApi = inject(StructureApiService);
  private readonly besoinService = inject(BesoinService);
  private readonly notificationService = inject(NotificationService);

  protected readonly priorites: PrioriteBesoin[] = ['BASSE', 'NORMALE', 'HAUTE', 'URGENTE'];

  protected readonly categories = signal<CategorieMateriel[]>([]);
  protected readonly structure = signal<StructureBeneficiaire | null>(null);
  protected readonly besoins = signal<Besoin[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly busyId = signal<string | null>(null);
  protected readonly errorMessage = signal('');
  protected readonly editingId = signal<string | null>(null);
  protected readonly pendingAction = signal<PendingBesoinAction | null>(null);

  protected readonly structureValidee = computed(() => this.structure()?.statut === 'VALIDEE');

  protected readonly form = this.fb.nonNullable.group({
    categorieId: [0, [Validators.required, Validators.min(1)]],
    titre: ['', [Validators.required, Validators.maxLength(150)]],
    description: [''],
    quantiteDemandee: [1, [Validators.required, Validators.min(1)]],
    unite: ['', [Validators.required, Validators.maxLength(50)]],
    priorite: ['NORMALE' as PrioriteBesoin, [Validators.required]],
    region: ['', [Validators.required, Validators.maxLength(100)]],
    ville: ['', [Validators.required, Validators.maxLength(100)]],
    echeance: [''],
  });

  ngOnInit(): void {
    this.chargerDonnees();
  }

  chargerDonnees(): void {
    this.loading.set(true);
    this.errorMessage.set('');

    this.besoinService.getCategories().subscribe({
      next: (cats) => {
        this.categories.set(cats);
        if (!this.editingId() && cats.length > 0 && !this.form.controls.categorieId.value) {
          this.form.patchValue({
            categorieId: cats[0].id,
            unite: cats[0].uniteParDefaut,
          });
        }
      },
      error: () => this.categories.set([]),
    });

    this.authService.getProfil().subscribe({
      next: (user) => {
        if (!user.structureId) {
          this.structure.set(null);
          this.besoins.set([]);
          this.loading.set(false);
          return;
        }

        this.structureApi.getStructure(user.structureId).subscribe({
          next: (s) => {
            this.structure.set(s);
            if (!this.editingId() && !this.form.controls.region.value) {
              this.form.patchValue({ region: s.region, ville: s.ville });
            }
          },
          error: () => this.structure.set(null),
        });

        this.chargerMesBesoins();
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(err, 'Impossible de vérifier votre compte.')
        );
      },
    });
  }

  chargerMesBesoins(): void {
    this.besoinService.getMesBesoins().subscribe({
      next: (list) => {
        this.besoins.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(
            err,
            'Impossible de charger les besoins de votre structure.'
          )
        );
      },
    });
  }

  onCategorieChange(rawId: string | number): void {
    const id = Number(rawId);
    const cat = this.categories().find((c) => c.id === id);
    if (cat) {
      this.form.patchValue({
        categorieId: id,
        unite: cat.uniteParDefaut,
      });
    }
  }

  enregistrer(): void {
    this.errorMessage.set('');
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const payload: CreateBesoinRequest = {
      categorieId: Number(raw.categorieId),
      titre: raw.titre.trim(),
      description: raw.description.trim() || null,
      quantiteDemandee: Number(raw.quantiteDemandee),
      unite: raw.unite.trim(),
      priorite: raw.priorite,
      region: raw.region.trim(),
      ville: raw.ville.trim(),
      echeance: raw.echeance || null,
    };

    const currentEditId = this.editingId();
    this.saving.set(true);

    const request$ = currentEditId
      ? this.besoinService.updateBesoin(currentEditId, payload)
      : this.besoinService.createBesoin(payload);

    request$.subscribe({
      next: (saved) => {
        this.saving.set(false);
        if (currentEditId) {
          this.besoins.update((list) => list.map((b) => (b.id === saved.id ? saved : b)));
          this.notificationService.success('Besoin mis à jour.');
        } else {
          this.besoins.update((list) => [saved, ...list]);
          this.notificationService.success('Besoin créé en brouillon.');
        }
        this.reinitialiserFormulaire();
      },
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(err, 'Impossible d’enregistrer le besoin.')
        );
      },
    });
  }

  commencerEdition(besoin: Besoin): void {
    this.editingId.set(besoin.id);
    this.form.patchValue({
      categorieId: besoin.categorieId,
      titre: besoin.titre,
      description: besoin.description ?? '',
      quantiteDemandee: besoin.quantiteDemandee,
      unite: besoin.unite,
      priorite: besoin.priorite,
      region: besoin.region,
      ville: besoin.ville,
      echeance: besoin.echeance ?? '',
    });
  }

  reinitialiserFormulaire(): void {
    this.editingId.set(null);
    const firstCat = this.categories()[0];
    const currentStruct = this.structure();
    this.form.reset({
      categorieId: firstCat ? firstCat.id : 0,
      titre: '',
      description: '',
      quantiteDemandee: 1,
      unite: firstCat ? firstCat.uniteParDefaut : '',
      priorite: 'NORMALE',
      region: currentStruct?.region ?? '',
      ville: currentStruct?.ville ?? '',
      echeance: '',
    });
  }

  publier(besoin: Besoin): void {
    if (!this.structureValidee()) {
      return;
    }
    this.busyId.set(besoin.id);
    this.besoinService.publierBesoin(besoin.id).subscribe({
      next: (updated) => {
        this.replaceBesoin(updated);
        this.busyId.set(null);
        this.notificationService.success(`Besoin « ${updated.titre} » publié.`);
      },
      error: (err) => {
        this.busyId.set(null);
        this.notificationService.error(
          this.notificationService.extractErrorMessage(err, 'Impossible de publier le besoin.')
        );
      },
    });
  }

  ouvrirCloture(besoin: Besoin): void {
    this.pendingAction.set({ type: 'CLOTURER', besoin });
  }

  ouvrirAnnulation(besoin: Besoin): void {
    this.pendingAction.set({ type: 'ANNULER', besoin });
  }

  fermerDialogue(): void {
    this.pendingAction.set(null);
  }

  confirmerAction(): void {
    const action = this.pendingAction();
    if (!action) {
      return;
    }
    this.pendingAction.set(null);
    this.busyId.set(action.besoin.id);

    const request$ =
      action.type === 'CLOTURER'
        ? this.besoinService.cloturerBesoin(action.besoin.id)
        : this.besoinService.annulerBesoin(action.besoin.id);

    request$.subscribe({
      next: (updated) => {
        this.replaceBesoin(updated);
        this.busyId.set(null);
        const msg =
          action.type === 'CLOTURER'
            ? `Besoin « ${updated.titre} » clôturé.`
            : `Besoin « ${updated.titre} » annulé.`;
        this.notificationService.success(msg);
      },
      error: (err) => {
        this.busyId.set(null);
        this.notificationService.error(
          this.notificationService.extractErrorMessage(err, 'Action impossible.')
        );
      },
    });
  }

  statutBadgeClass(statut: StatutBesoin): string {
    switch (statut) {
      case 'PUBLIE':
        return 'badge badge-success';
      case 'BROUILLON':
        return 'badge badge-warning';
      case 'CLOTURE':
        return 'badge badge-info';
      case 'ANNULE':
        return 'badge badge-danger';
    }
  }

  couvertureBadgeClass(etat: EtatCouverture): string {
    switch (etat) {
      case 'COUVERT':
        return 'badge badge-success';
      case 'PARTIELLEMENT_COUVERT':
        return 'badge badge-warning';
      case 'NON_COUVERT':
        return 'badge badge-danger';
    }
  }

  private replaceBesoin(updated: Besoin): void {
    this.besoins.update((list) => list.map((b) => (b.id === updated.id ? updated : b)));
  }
}

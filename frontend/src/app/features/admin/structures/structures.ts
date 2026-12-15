import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { StatutStructure, StructureBeneficiaire } from '../../../core/models/auth.models';
import { AdminApiService } from '../../../core/services/api.services';
import { ConfirmDialog } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { NotificationService } from '../../../shared/services/notification.service';

interface PendingStructureAction {
  type: 'REFUSER' | 'SUSPENDRE';
  structure: StructureBeneficiaire;
}

@Component({
  selector: 'app-structures',
  imports: [FormsModule, DatePipe, RouterLink, ConfirmDialog],
  templateUrl: './structures.html',
  styleUrl: './structures.scss',
})
export class Structures implements OnInit {
  private readonly adminApi = inject(AdminApiService);
  private readonly notificationService = inject(NotificationService);

  protected readonly loading = signal(true);
  protected readonly busyId = signal<string | null>(null);
  protected readonly errorMessage = signal('');
  protected readonly structures = signal<StructureBeneficiaire[]>([]);
  protected readonly filtreStatut = signal<StatutStructure | ''>('');
  protected readonly pendingAction = signal<PendingStructureAction | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.adminApi.listStructures(this.filtreStatut()).subscribe({
      next: (list) => {
        this.structures.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(
            err,
            'Impossible de charger la liste des structures.'
          )
        );
      },
    });
  }

  onFiltreChange(statut: StatutStructure | ''): void {
    this.filtreStatut.set(statut);
    this.charger();
  }

  valider(structure: StructureBeneficiaire): void {
    this.busyId.set(structure.id);
    this.adminApi.validerStructure(structure.id).subscribe({
      next: (updated) => {
        this.replaceStructure(updated);
        this.busyId.set(null);
        this.notificationService.success(`Structure « ${updated.nom} » validée.`);
      },
      error: (err) => {
        this.busyId.set(null);
        this.notificationService.error(
          this.notificationService.extractErrorMessage(err, 'Erreur lors de la validation.')
        );
      },
    });
  }

  ouvrirRefus(structure: StructureBeneficiaire): void {
    this.pendingAction.set({ type: 'REFUSER', structure });
  }

  ouvrirSuspension(structure: StructureBeneficiaire): void {
    this.pendingAction.set({ type: 'SUSPENDRE', structure });
  }

  fermerDialogue(): void {
    this.pendingAction.set(null);
  }

  confirmerAction(motif: string): void {
    const action = this.pendingAction();
    if (!action) {
      return;
    }
    this.pendingAction.set(null);
    this.busyId.set(action.structure.id);

    const request$ =
      action.type === 'REFUSER'
        ? this.adminApi.refuserStructure(action.structure.id, motif)
        : this.adminApi.suspendreStructure(action.structure.id, motif);

    request$.subscribe({
      next: (updated) => {
        this.replaceStructure(updated);
        this.busyId.set(null);
        const msg =
          action.type === 'REFUSER'
            ? `Structure « ${updated.nom} » refusée.`
            : `Structure « ${updated.nom} » suspendue.`;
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

  badgeClass(statut: StatutStructure): string {
    switch (statut) {
      case 'VALIDEE':
        return 'badge badge-success';
      case 'EN_ATTENTE':
        return 'badge badge-warning';
      case 'REFUSEE':
      case 'SUSPENDUE':
        return 'badge badge-danger';
    }
  }

  private replaceStructure(updated: StructureBeneficiaire): void {
    const filter = this.filtreStatut();
    this.structures.update((list) => {
      const next = list.map((item) => (item.id === updated.id ? updated : item));
      return filter ? next.filter((item) => item.statut === filter) : next;
    });
  }
}

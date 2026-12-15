import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { RoleCode, StatutUtilisateur, Utilisateur } from '../../../core/models/auth.models';
import { AdminApiService } from '../../../core/services/api.services';
import { ConfirmDialog } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { NotificationService } from '../../../shared/services/notification.service';

interface PendingStatusChange {
  user: Utilisateur;
  targetStatut: StatutUtilisateur;
}

@Component({
  selector: 'app-admin-utilisateurs',
  imports: [DatePipe, RouterLink, ConfirmDialog],
  templateUrl: './utilisateurs.html',
  styleUrl: './utilisateurs.scss',
})
export class AdminUtilisateurs implements OnInit {
  private readonly adminApi = inject(AdminApiService);
  private readonly notificationService = inject(NotificationService);

  protected readonly allRoles: RoleCode[] = ['DONATEUR', 'REPRESENTANT', 'COORDINATEUR', 'ADMIN'];

  protected readonly loading = signal(true);
  protected readonly busyId = signal<string | null>(null);
  protected readonly errorMessage = signal('');
  protected readonly utilisateurs = signal<Utilisateur[]>([]);
  protected readonly selectedRoles = signal<Record<string, RoleCode[]>>({});
  protected readonly pendingStatusChange = signal<PendingStatusChange | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.adminApi.listUtilisateurs().subscribe({
      next: (list) => {
        this.utilisateurs.set(list);
        const map: Record<string, RoleCode[]> = {};
        for (const u of list) {
          map[u.id] = [...u.roles];
        }
        this.selectedRoles.set(map);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          this.notificationService.extractErrorMessage(
            err,
            'Impossible de charger la liste des utilisateurs.'
          )
        );
      },
    });
  }

  isRoleChecked(userId: string, role: RoleCode): boolean {
    return (this.selectedRoles()[userId] ?? []).includes(role);
  }

  toggleRole(userId: string, role: RoleCode): void {
    this.selectedRoles.update((current) => {
      const existing = current[userId] ?? [];
      const next = existing.includes(role)
        ? existing.filter((r) => r !== role)
        : [...existing, role];
      return { ...current, [userId]: next };
    });
  }

  enregistrerRoles(user: Utilisateur): void {
    const roles = this.selectedRoles()[user.id] ?? [];
    if (roles.length === 0) {
      this.notificationService.error('Veuillez sélectionner au moins un rôle.');
      return;
    }

    this.busyId.set(user.id);
    this.adminApi.updateRoles(user.id, roles).subscribe({
      next: (updated) => {
        this.replaceUser(updated);
        this.busyId.set(null);
        this.notificationService.success(`Rôles mis à jour pour ${updated.nom}.`);
      },
      error: (err) => {
        this.busyId.set(null);
        this.notificationService.error(
          this.notificationService.extractErrorMessage(err, 'Impossible de modifier les rôles.')
        );
      },
    });
  }

  ouvrirChangementStatut(user: Utilisateur): void {
    const targetStatut: StatutUtilisateur = user.statut === 'ACTIF' ? 'SUSPENDU' : 'ACTIF';
    this.pendingStatusChange.set({ user, targetStatut });
  }

  fermerDialogue(): void {
    this.pendingStatusChange.set(null);
  }

  confirmerChangementStatut(): void {
    const pending = this.pendingStatusChange();
    if (!pending) {
      return;
    }
    this.pendingStatusChange.set(null);
    this.busyId.set(pending.user.id);

    this.adminApi.updateStatutUtilisateur(pending.user.id, pending.targetStatut).subscribe({
      next: (updated) => {
        this.replaceUser(updated);
        this.busyId.set(null);
        const msg =
          updated.statut === 'SUSPENDU'
            ? `Compte de ${updated.nom} suspendu.`
            : `Compte de ${updated.nom} réactivé.`;
        this.notificationService.success(msg);
      },
      error: (err) => {
        this.busyId.set(null);
        this.notificationService.error(
          this.notificationService.extractErrorMessage(err, 'Impossible de modifier le statut.')
        );
      },
    });
  }

  private replaceUser(updated: Utilisateur): void {
    this.utilisateurs.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
    this.selectedRoles.update((map) => ({ ...map, [updated.id]: [...updated.roles] }));
  }
}

import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NotificationService } from '../../../shared/services/notification.service';
import {
  Besoin,
  CategorieMateriel,
  EtatCouverture,
  PrioriteBesoin,
} from '../besoin.models';
import { BesoinService } from '../besoin.service';

@Component({
  selector: 'app-besoin-list',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './besoin-list.html',
  styleUrl: './besoin-list.scss',
})
export class BesoinList implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly besoinService = inject(BesoinService);
  private readonly notificationService = inject(NotificationService);
  protected readonly authService = inject(AuthService);

  protected readonly priorites: PrioriteBesoin[] = ['BASSE', 'NORMALE', 'HAUTE', 'URGENTE'];

  protected readonly categories = signal<CategorieMateriel[]>([]);
  protected readonly besoins = signal<Besoin[]>([]);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');

  protected readonly page = signal(0);
  protected readonly pageSize = 9;
  protected readonly totalPages = signal(0);
  protected readonly totalElements = signal(0);

  protected readonly filterForm = this.fb.nonNullable.group({
    categorieId: [''],
    region: [''],
    ville: [''],
    priorite: ['' as PrioriteBesoin | ''],
  });

  ngOnInit(): void {
    this.chargerCategories();
    this.chargerBesoins();
  }

  chargerCategories(): void {
    this.besoinService.getCategories().subscribe({
      next: (list) => this.categories.set(list),
      error: () => this.categories.set([]),
    });
  }

  chargerBesoins(pageIndex = this.page()): void {
    this.loading.set(true);
    this.errorMessage.set('');
    const raw = this.filterForm.getRawValue();

    this.besoinService
      .getPublicBesoins(
        {
          categorieId: raw.categorieId || null,
          region: raw.region || null,
          ville: raw.ville || null,
          priorite: raw.priorite || null,
        },
        pageIndex,
        this.pageSize
      )
      .subscribe({
        next: (response) => {
          this.besoins.set(response.content);
          this.page.set(response.number);
          this.totalPages.set(response.totalPages);
          this.totalElements.set(response.totalElements);
          this.loading.set(false);
        },
        error: (err) => {
          this.loading.set(false);
          this.errorMessage.set(
            this.notificationService.extractErrorMessage(
              err,
              'Impossible de charger la liste des besoins.'
            )
          );
        },
      });
  }

  appliquerFiltres(): void {
    this.chargerBesoins(0);
  }

  reinitialiserFiltres(): void {
    this.filterForm.reset({
      categorieId: '',
      region: '',
      ville: '',
      priorite: '',
    });
    this.chargerBesoins(0);
  }

  pagePrecedente(): void {
    if (this.page() > 0) {
      this.chargerBesoins(this.page() - 1);
    }
  }

  pageSuivante(): void {
    if (this.page() + 1 < this.totalPages()) {
      this.chargerBesoins(this.page() + 1);
    }
  }

  couverturePourcent(besoin: Besoin): number {
    if (besoin.quantiteDemandee <= 0) {
      return 0;
    }
    return Math.min(100, Math.round((besoin.quantiteCouverte / besoin.quantiteDemandee) * 100));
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

  couvertureLibelle(etat: EtatCouverture): string {
    switch (etat) {
      case 'COUVERT':
        return 'Couvert';
      case 'PARTIELLEMENT_COUVERT':
        return 'Partiellement couvert';
      case 'NON_COUVERT':
        return 'Non couvert';
    }
  }

  prioriteBadgeClass(priorite: PrioriteBesoin): string {
    switch (priorite) {
      case 'URGENTE':
        return 'badge badge-danger';
      case 'HAUTE':
        return 'badge badge-warning';
      case 'NORMALE':
        return 'badge badge-neutral';
      case 'BASSE':
        return 'badge badge-neutral';
    }
  }

  libellePriorite(priorite: PrioriteBesoin): string {
    return priorite.charAt(0) + priorite.slice(1).toLowerCase();
  }
}

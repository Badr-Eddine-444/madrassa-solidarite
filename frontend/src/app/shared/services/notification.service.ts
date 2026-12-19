import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { ApiError } from '../../core/models/auth.models';

export type NotificationType = 'success' | 'error' | 'warning' | 'info';

export interface NotificationItem {
  id: number;
  type: NotificationType;
  message: string;
}

@Injectable({
  providedIn: 'root',
})
export class NotificationService {
  private nextId = 1;
  private readonly itemsSignal = signal<NotificationItem[]>([]);

  readonly notifications = this.itemsSignal.asReadonly();

  success(message: string): void {
    this.push('success', message, 5000);
  }

  error(message: string): void {
    this.push('error', message, 7000);
  }

  warning(message: string): void {
    this.push('warning', message, 6000);
  }

  info(message: string): void {
    this.push('info', message, 5000);
  }

  dismiss(id: number): void {
    this.itemsSignal.update((list) => list.filter((item) => item.id !== id));
  }

  extractErrorMessage(error: unknown, fallback = 'Une erreur est survenue.'): string {
    if (error instanceof HttpErrorResponse) {
      const payload = error.error as (Partial<ApiError> & { detail?: unknown }) | string | null;
      if (payload && typeof payload === 'object') {
        const message =
          typeof payload.message === 'string' && payload.message.trim()
            ? payload.message
            : typeof payload.detail === 'string' && payload.detail.trim()
              ? payload.detail
              : null;
        if (message) {
          return message;
        }
      }
      if (typeof payload === 'string' && payload.trim()) {
        return payload;
      }
      if (error.status === 0) {
        return 'Impossible de contacter le serveur. Vérifiez votre connexion.';
      }
    }
    return fallback;
  }

  private push(type: NotificationType, message: string, durationMs: number): void {
    const id = this.nextId++;
    this.itemsSignal.update((list) => [...list, { id, type, message }]);
    setTimeout(() => this.dismiss(id), durationMs);
  }
}

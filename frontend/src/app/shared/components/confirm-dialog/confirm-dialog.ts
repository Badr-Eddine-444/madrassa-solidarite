import { Component, HostListener, effect, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-confirm-dialog',
  imports: [FormsModule],
  templateUrl: './confirm-dialog.html',
  styleUrl: './confirm-dialog.scss',
})
export class ConfirmDialog {
  readonly open = input<boolean>(false);
  readonly title = input<string>('Confirmer l’action');
  readonly message = input<string>('Êtes-vous sûr de vouloir poursuivre ?');
  readonly confirmLabel = input<string>('Confirmer');
  readonly cancelLabel = input<string>('Annuler');
  readonly danger = input<boolean>(false);
  readonly showReason = input<boolean>(false);
  readonly requireReason = input<boolean>(false);
  readonly reasonLabel = input<string>('Motif');
  readonly reasonPlaceholder = input<string>('Précisez le motif...');

  readonly confirmed = output<string>();
  readonly cancelled = output<void>();

  protected readonly reason = signal('');
  protected readonly reasonError = signal('');

  constructor() {
    effect(() => {
      if (this.open()) {
        this.reason.set('');
        this.reasonError.set('');
      }
    });
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.open()) {
      this.cancel();
    }
  }

  confirm(): void {
    const trimmed = this.reason().trim();
    if (this.showReason() && this.requireReason() && !trimmed) {
      this.reasonError.set('Le motif est obligatoire.');
      return;
    }
    this.reasonError.set('');
    this.confirmed.emit(trimmed);
  }

  cancel(): void {
    this.reasonError.set('');
    this.cancelled.emit();
  }
}

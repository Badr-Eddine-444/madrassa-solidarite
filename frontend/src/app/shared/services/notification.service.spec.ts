import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  let service: NotificationService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(NotificationService);
  });

  it('lit payload.message en priorité', () => {
    const err = new HttpErrorResponse({
      status: 400,
      error: { message: 'Message standard', detail: 'Détail RFC 7807' },
    });
    expect(service.extractErrorMessage(err)).toBe('Message standard');
  });

  it('lit payload.detail pour les erreurs ProblemDetail RFC 7807 (8083/8084)', () => {
    const err = new HttpErrorResponse({
      status: 409,
      error: { detail: 'Transition interdite : CLOTUREE → EN_COURS (RM-09)', code: 'CONFLIT_METIER' },
    });
    expect(service.extractErrorMessage(err)).toBe(
      'Transition interdite : CLOTUREE → EN_COURS (RM-09)'
    );
  });

  it('retourne le message de repli si aucun message ni detail exploitable', () => {
    const err = new HttpErrorResponse({ status: 500, error: {} });
    expect(service.extractErrorMessage(err, 'Erreur générique')).toBe('Erreur générique');
  });
});

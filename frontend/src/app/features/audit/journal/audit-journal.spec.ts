import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { AuditJournal } from './audit-journal';

describe('AuditJournal', () => {
  let component: AuditJournal;
  let fixture: ComponentFixture<AuditJournal>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AuditJournal],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(AuditJournal);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

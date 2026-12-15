import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { DonList } from './don-list';

describe('DonList', () => {
  let component: DonList;
  let fixture: ComponentFixture<DonList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DonList],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(DonList);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DonList } from './don-list';

describe('DonList', () => {
  let component: DonList;
  let fixture: ComponentFixture<DonList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DonList],
    }).compileComponents();

    fixture = TestBed.createComponent(DonList);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

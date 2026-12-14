import { ComponentFixture, TestBed } from '@angular/core/testing';

import { BesoinList } from './besoin-list';

describe('BesoinList', () => {
  let component: BesoinList;
  let fixture: ComponentFixture<BesoinList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [BesoinList],
    }).compileComponents();

    fixture = TestBed.createComponent(BesoinList);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

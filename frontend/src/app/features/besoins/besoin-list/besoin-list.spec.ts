import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BesoinList } from './besoin-list';

describe('BesoinList', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [BesoinList],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
  });

  it('should create', () => {
    const fixture = TestBed.createComponent(BesoinList);
    expect(fixture.componentInstance).toBeTruthy();
  });
});

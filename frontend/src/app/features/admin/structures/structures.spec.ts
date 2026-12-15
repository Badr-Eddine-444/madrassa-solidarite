import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Structures } from './structures';

describe('Structures', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Structures],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
  });

  it('should create', () => {
    const fixture = TestBed.createComponent(Structures);
    expect(fixture.componentInstance).toBeTruthy();
  });
});

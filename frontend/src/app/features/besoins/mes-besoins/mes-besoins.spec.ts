import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { StructureBeneficiaire, Utilisateur } from '../../../core/models/auth.models';
import { StructureApiService } from '../../../core/services/api.services';
import { Besoin, CategorieMateriel } from '../besoin.models';
import { BesoinService } from '../besoin.service';
import { MesBesoins } from './mes-besoins';

describe('MesBesoins', () => {
  const categories: CategorieMateriel[] = [
    { id: 1, libelle: 'Cahiers', uniteParDefaut: 'cahiers' },
  ];

  const user: Utilisateur = {
    id: 'u-1',
    nom: 'Salma Rep',
    email: 'salma@madrassa.ma',
    statut: 'ACTIF',
    structureId: 's-1',
    roles: ['REPRESENTANT'],
    dateCreation: '2026-12-14T10:00:00',
  };

  const structureEnAttente: StructureBeneficiaire = {
    id: 's-1',
    nom: 'École Al Amal',
    type: 'ECOLE',
    region: 'Rabat-Salé-Kénitra',
    ville: 'Rabat',
    contact: '0600000000',
    statut: 'EN_ATTENTE',
    motif: null,
    dateValidation: null,
  };

  const createdBesoin: Besoin = {
    id: 'b-1',
    structureId: 's-1',
    categorieId: 1,
    categorieLibelle: 'Cahiers',
    titre: 'Cahiers 96 pages',
    description: null,
    quantiteDemandee: 50,
    unite: 'cahiers',
    priorite: 'HAUTE',
    region: 'Rabat-Salé-Kénitra',
    ville: 'Rabat',
    echeance: null,
    statut: 'BROUILLON',
    version: 0,
    dateCreation: '2026-12-14T10:05:00',
    quantiteCouverte: 0,
    etatCouverture: 'NON_COUVERT',
  };

  let besoinServiceMock: {
    getCategories: ReturnType<typeof vi.fn>;
    getMesBesoins: ReturnType<typeof vi.fn>;
    createBesoin: ReturnType<typeof vi.fn>;
    updateBesoin: ReturnType<typeof vi.fn>;
    publierBesoin: ReturnType<typeof vi.fn>;
    cloturerBesoin: ReturnType<typeof vi.fn>;
    annulerBesoin: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    besoinServiceMock = {
      getCategories: vi.fn().mockReturnValue(of(categories)),
      getMesBesoins: vi.fn().mockReturnValue(of([])),
      createBesoin: vi.fn().mockReturnValue(of(createdBesoin)),
      updateBesoin: vi.fn(),
      publierBesoin: vi.fn(),
      cloturerBesoin: vi.fn(),
      annulerBesoin: vi.fn(),
    };

    const authMock = {
      getProfil: vi.fn().mockReturnValue(of(user)),
    };

    const structureMock = {
      getStructure: vi.fn().mockReturnValue(of(structureEnAttente)),
    };

    await TestBed.configureTestingModule({
      imports: [MesBesoins],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        { provide: BesoinService, useValue: besoinServiceMock },
        { provide: AuthService, useValue: authMock },
        { provide: StructureApiService, useValue: structureMock },
      ],
    }).compileComponents();
  });

  it('invalide le formulaire quand quantiteDemandee <= 0', () => {
    const fixture = TestBed.createComponent(MesBesoins);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    component['form'].patchValue({
      categorieId: 1,
      titre: 'Cahiers',
      quantiteDemandee: 0,
      unite: 'cahiers',
      priorite: 'HAUTE',
      region: 'Rabat-Salé-Kénitra',
      ville: 'Rabat',
    });

    expect(component['form'].invalid).toBe(true);
    component.enregistrer();
    expect(besoinServiceMock.createBesoin).not.toHaveBeenCalled();
  });

  it('soumet le formulaire lorsque les champs obligatoires sont valides', () => {
    const fixture = TestBed.createComponent(MesBesoins);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    component['form'].patchValue({
      categorieId: 1,
      titre: 'Cahiers 96 pages',
      quantiteDemandee: 50,
      unite: 'cahiers',
      priorite: 'HAUTE',
      region: 'Rabat-Salé-Kénitra',
      ville: 'Rabat',
    });

    expect(component['form'].valid).toBe(true);
    component.enregistrer();

    expect(besoinServiceMock.createBesoin).toHaveBeenCalledWith(
      expect.objectContaining({
        categorieId: 1,
        titre: 'Cahiers 96 pages',
        quantiteDemandee: 50,
        unite: 'cahiers',
        priorite: 'HAUTE',
        region: 'Rabat-Salé-Kénitra',
        ville: 'Rabat',
      })
    );
  });

  it('affiche l’alerte RM-01 tant que la structure n’est pas VALIDEE', () => {
    const fixture = TestBed.createComponent(MesBesoins);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('RM-01');
    expect(text).toContain('EN_ATTENTE');
  });
});

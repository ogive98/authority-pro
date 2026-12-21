import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { SessionService } from '../../core/auth/session.service';
import { initI18nTesting, provideI18nTesting } from '../../core/i18n/i18n.testing';
import { InventoryService } from '../../core/inventory/inventory.service';
import { InventoryView, ScopedAccess } from '../../core/models';
import { ScopeService } from '../../core/scope/scope.service';
import { Shell } from './shell';

const activeScope: ScopedAccess = {
  tenantId: 't',
  tenantName: 'Tenant A',
  companyId: 'c',
  companyName: 'Société A1',
  authorizationRevision: 1,
  roles: [],
  permissions: [],
};

function inventoryWith(contributions: InventoryView['uiContributions']): InventoryView {
  return { buildRevision: 'rev-p10', modules: [], uiContributions: contributions };
}

describe('Shell', () => {
  beforeEach(() => TestBed.resetTestingModule());

  function mount(
    options: {
      language?: 'fr' | 'en' | 'ar';
      logout?: () => Promise<void>;
      scope?: ScopedAccess | null;
      inventory?: InventoryView | null;
    } = {},
  ) {
    const session = {
      state: signal('authenticated'),
      profile: signal({
        userId: 'u',
        displayName: 'Opérateur',
        login: 'operator',
        memberships: [],
      }),
      login: vi.fn(),
      logout: vi.fn(options.logout ?? (async () => undefined)),
      restore: vi.fn(),
    };
    const clear = vi.fn();
    const ensureLoaded = vi.fn();
    const load = vi.fn();
    TestBed.configureTestingModule({
      imports: [Shell],
      providers: [
        provideRouter([]),
        ...provideI18nTesting(),
        { provide: SessionService, useValue: session },
        {
          provide: ScopeService,
          useValue: {
            scope: signal(options.scope ?? null).asReadonly(),
            status: signal(options.scope ? 'ready' : 'idle').asReadonly(),
            failure: signal(null).asReadonly(),
            select: vi.fn(),
            clear,
          },
        },
        {
          provide: InventoryService,
          useValue: {
            inventory: signal(options.inventory ?? null).asReadonly(),
            status: signal('idle').asReadonly(),
            failure: signal(null).asReadonly(),
            load,
            ensureLoaded,
          },
        },
      ],
    });
    const router = TestBed.inject(Router);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    initI18nTesting(options.language ?? 'fr');
    const fixture = TestBed.createComponent(Shell);
    fixture.detectChanges();
    return {
      fixture,
      element: fixture.nativeElement as HTMLElement,
      session,
      clear,
      ensureLoaded,
      load,
    };
  }

  function navHrefs(element: HTMLElement): (string | null)[] {
    return Array.from(element.querySelectorAll('nav a')).map((link) => link.getAttribute('href'));
  }

  it('logs out, clears the scope and returns to login', async () => {
    const { element, fixture, session, clear } = mount();
    const router = TestBed.inject(Router);
    const button = element.querySelector('header button') as HTMLButtonElement;
    button.click();
    await fixture.whenStable();

    expect(session.logout).toHaveBeenCalledTimes(1);
    expect(clear).toHaveBeenCalledTimes(1);
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
  });

  it('renders the active scope label', () => {
    const { element } = mount({ scope: activeScope });
    expect(element.textContent).toContain('Tenant A — Société A1');
  });

  it('offers a skip link into a focusable main landmark', () => {
    const { element } = mount();
    const skip = element.querySelector('a.skip') as HTMLAnchorElement;
    expect(skip.getAttribute('href')).toBe('#main');
    const main = element.querySelector('main#main') as HTMLElement;
    expect(main).not.toBeNull();
    expect(main.getAttribute('tabindex')).toBe('-1');
  });

  it('labels the navigation and the live scope region from the active language', () => {
    const { element } = mount({ language: 'en' });
    const nav = element.querySelector('nav') as HTMLElement;
    expect(nav.getAttribute('aria-label')).toBe('Main navigation');
    expect(nav.textContent).toContain('Overview');
    expect(nav.textContent).toContain('Inventory');
    expect(nav.textContent).toContain('Audit');
    expect(element.textContent).toContain('No active scope');
    const scope = element.querySelector('.scope') as HTMLElement;
    expect(scope.getAttribute('aria-live')).toBe('polite');
  });

  it('keeps the logout button disabled and single-shot while signing out', async () => {
    const { element, fixture, session } = mount({ logout: () => new Promise(() => undefined) });
    const button = element.querySelector('header button') as HTMLButtonElement;
    button.click();
    fixture.detectChanges();
    expect(session.logout).toHaveBeenCalledTimes(1);
    expect(button.disabled).toBe(true);
    expect(button.textContent).toContain('Déconnexion…');
    button.click();
    expect(session.logout).toHaveBeenCalledTimes(1);
  });

  it('keeps the compiled navigation unchanged when no contribution is declared', () => {
    const { element, ensureLoaded } = mount({
      language: 'en',
      scope: activeScope,
      inventory: inventoryWith([]),
    });
    expect(navHrefs(element)).toEqual([
      '/app/overview',
      '/app/inventory',
      '/app/audit',
      '/app/tenants',
      '/app/preferences',
    ]);
    expect(ensureLoaded).toHaveBeenCalledTimes(1);
  });

  it('shows a declared navigation entry only when its permission is granted', () => {
    const contribution = {
      id: 'sales.orders',
      kind: 'navigation',
      routeKey: 'audit',
      permission: 'sales.order.view',
      moduleId: 'runtime',
    };
    const granted = mount({
      language: 'en',
      scope: { ...activeScope, permissions: ['sales.order.view'] },
      inventory: inventoryWith([contribution]),
    });
    const links = Array.from(granted.element.querySelectorAll('nav a'));
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/app/overview',
      '/app/inventory',
      '/app/audit',
      '/app/tenants',
      '/app/preferences',
      '/app/audit',
    ]);
    expect(links[links.length - 1].textContent).toContain('Audit');

    TestBed.resetTestingModule();
    const hidden = mount({
      language: 'en',
      scope: { ...activeScope, permissions: [] },
      inventory: inventoryWith([contribution]),
    });
    expect(hidden.element.querySelectorAll('nav a')).toHaveLength(5);
  });

  it('ignores and reports an unknown route key without turning it into a route', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const { element, fixture } = mount({
      language: 'en',
      scope: { ...activeScope, permissions: ['sales.order.view'] },
      inventory: inventoryWith([
        {
          id: 'sales.orders',
          kind: 'navigation',
          routeKey: 'sales.orders',
          permission: 'sales.order.view',
          moduleId: 'runtime',
        },
      ]),
    });
    expect(element.querySelectorAll('nav a')).toHaveLength(5);
    expect(element.innerHTML).not.toContain('sales.orders');
    expect(fixture.componentInstance.ignoredRouteKeys()).toEqual(['sales.orders']);
    expect(warn).toHaveBeenCalledWith('ui-contribution: ignored unknown route keys', [
      'sales.orders',
    ]);
    warn.mockRestore();
  });
});

import { Route, Routes } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { routes } from './app.routes';
import { authGuard } from './core/auth/auth.guard';
import { DICTIONARIES } from './core/i18n/catalog';
import { scopeGuard } from './core/scope/scope.guard';
import { AuditPage } from './features/audit/audit';
import { InventoryPage } from './features/inventory/inventory';
import { LoginPage } from './features/login/login';
import { NotFoundPage } from './features/not-found/not-found';
import { OverviewPage } from './features/overview/overview';
import { PreferencesPage } from './features/preferences/preferences';
import { Shell } from './features/shell/shell';
import { TenantsPage } from './features/tenants/tenants';

function top(path: string): Route {
  const route = routes.find((candidate) => candidate.path === path);
  if (!route) throw new Error(`Route racine introuvable : ${path}`);
  return route;
}

function child(path: string): Route {
  const route = top('app').children?.find((candidate) => candidate.path === path);
  if (!route) throw new Error(`Route enfant introuvable : ${path}`);
  return route;
}

function titledRoutes(routeList: Routes): Route[] {
  return routeList.flatMap((route) => [
    ...(typeof route.data?.['titleKey'] === 'string' ? [route] : []),
    ...(route.children ? titledRoutes(route.children) : []),
  ]);
}

function resolveTitleKey(dictionary: unknown, key: string): unknown {
  return key.split('.').reduce<unknown>((node, part) => {
    if (node && typeof node === 'object' && part in node) {
      return (node as Record<string, unknown>)[part];
    }
    return undefined;
  }, dictionary);
}

describe('application routes', () => {
  it('declares the public entry, the guarded shell, the redirect and the wildcard', () => {
    expect(routes.map((route) => route.path)).toEqual(['login', 'app', '', '**']);
    expect(top('login').canActivate).toBeUndefined();
    expect(top('app').canActivate).toEqual([authGuard]);
    expect(top('').pathMatch).toBe('full');
    expect(top('').redirectTo).toBe('app');
  });

  it('keeps the shell children explicit and guards the scoped screens', () => {
    expect(top('app').children?.map((route) => route.path)).toEqual([
      '',
      'tenants',
      'overview',
      'inventory',
      'audit',
      'preferences',
    ]);
    expect(child('').pathMatch).toBe('full');
    expect(child('').redirectTo).toBe('tenants');
    expect(child('tenants').canActivate).toBeUndefined();
    expect(child('preferences').canActivate).toBeUndefined();
    for (const path of ['overview', 'inventory', 'audit']) {
      expect(child(path).canActivate).toEqual([scopeGuard]);
    }
  });

  it('loads every screen lazily through its declared component', async () => {
    const cases: [Route, unknown][] = [
      [top('login'), LoginPage],
      [top('app'), Shell],
      [child('tenants'), TenantsPage],
      [child('overview'), OverviewPage],
      [child('inventory'), InventoryPage],
      [child('audit'), AuditPage],
      [child('preferences'), PreferencesPage],
      [top('**'), NotFoundPage],
    ];
    for (const [route, component] of cases) {
      expect(route.loadComponent, `loadComponent manquant pour ${route.path}`).toBeTypeOf(
        'function',
      );
      await expect(Promise.resolve(route.loadComponent?.())).resolves.toBe(component);
    }
  });

  it('declares a title key for each screen in every language catalog', () => {
    const titled = titledRoutes(routes);
    expect(titled.map((route) => route.data?.['titleKey'])).toEqual([
      'titles.login',
      'titles.tenants',
      'titles.overview',
      'titles.inventory',
      'titles.audit',
      'titles.preferences',
      'titles.notFound',
    ]);
    for (const route of titled) {
      const key = route.data?.['titleKey'] as string;
      for (const [language, dictionary] of Object.entries(DICTIONARIES)) {
        const value = resolveTitleKey(dictionary, key);
        expect(value, `${key} absent du catalogue ${language}`).toBeTypeOf('string');
        expect(value).not.toBe('');
      }
    }
  });
});

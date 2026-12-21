import { describe, expect, it } from 'vitest';
import { routes } from '../../app.routes';
import { UiContributionView } from '../models';
import {
  COMPILED_ROUTE_TABLE,
  resolveUiContributions,
  STATIC_NAVIGATION_KEYS,
  staticNavigation,
} from './ui-contributions';

function contribution(overrides: Partial<UiContributionView> = {}): UiContributionView {
  return {
    id: 'sales.orders',
    kind: 'navigation',
    routeKey: 'audit',
    permission: 'sales.order.view',
    moduleId: 'runtime',
    ...overrides,
  };
}

describe('compiled UI route table', () => {
  it('maps exactly the statically compiled app routes and nothing else', () => {
    const appRoute = routes.find((route) => route.path === 'app');
    const compiled = (appRoute?.children ?? [])
      .filter((child) => child.path && child.path !== '')
      .map((child) => `/app/${child.path}`)
      .sort();
    expect(Object.keys(COMPILED_ROUTE_TABLE)).toEqual([...STATIC_NAVIGATION_KEYS]);
    expect(
      Object.values(COMPILED_ROUTE_TABLE)
        .map((route) => route.path)
        .sort(),
    ).toEqual(compiled);
    expect(staticNavigation().map((link) => link.path)).toEqual([
      '/app/overview',
      '/app/inventory',
      '/app/audit',
      '/app/tenants',
      '/app/preferences',
    ]);
  });

  it('resolves a declared navigation entry to its compiled path when the permission is granted', () => {
    const resolution = resolveUiContributions([contribution()], ['sales.order.view']);
    expect(resolution.unknownRouteKeys).toEqual([]);
    expect(resolution.declared).toEqual([
      {
        key: 'contribution:runtime:sales.orders',
        path: '/app/audit',
        titleKey: 'titles.audit',
      },
    ]);
  });

  it('hides an entry whose permission is absent', () => {
    const resolution = resolveUiContributions([contribution()], ['platform.inventory.read']);
    expect(resolution.declared).toEqual([]);
    expect(resolution.unknownRouteKeys).toEqual([]);
  });

  it('ignores and reports unknown route keys without ever yielding a route', () => {
    const resolution = resolveUiContributions(
      [
        contribution({ id: 'a', routeKey: 'sales.orders' }),
        contribution({ id: 'b', routeKey: 'sales.orders' }),
        contribution({ id: 'c', routeKey: 'constructor' }),
        contribution({ id: 'd', routeKey: '__proto__' }),
      ],
      ['sales.order.view'],
    );
    expect(resolution.declared).toEqual([]);
    expect(resolution.unknownRouteKeys).toEqual(['__proto__', 'constructor', 'sales.orders']);
  });

  it('ignores a kind other than navigation even with a compiled key', () => {
    const resolution = resolveUiContributions(
      [contribution({ kind: 'panel', routeKey: 'audit' })],
      ['sales.order.view'],
    );
    expect(resolution.declared).toEqual([]);
    expect(resolution.unknownRouteKeys).toEqual([]);
  });
});

import { TranslationKey } from '../i18n/catalog';
import { UiContributionView } from '../models';

export interface CompiledRoute {
  path: string;
  titleKey: TranslationKey;
}

export interface NavigationLink extends CompiledRoute {
  key: string;
}

export interface UiContributionResolution {
  declared: NavigationLink[];
  unknownRouteKeys: string[];
}

export const NAVIGATION_KIND = 'navigation';

// Closed key-to-route table: a contribution may only name a key present here, and nothing extends
// it at runtime.
export const COMPILED_ROUTE_TABLE: Readonly<Record<string, CompiledRoute>> = Object.freeze({
  overview: { path: '/app/overview', titleKey: 'titles.overview' },
  inventory: { path: '/app/inventory', titleKey: 'titles.inventory' },
  audit: { path: '/app/audit', titleKey: 'titles.audit' },
  tenants: { path: '/app/tenants', titleKey: 'titles.tenants' },
  preferences: { path: '/app/preferences', titleKey: 'titles.preferences' },
});

export const STATIC_NAVIGATION_KEYS: readonly string[] = Object.freeze([
  'overview',
  'inventory',
  'audit',
  'tenants',
  'preferences',
]);

export function staticNavigation(): NavigationLink[] {
  return STATIC_NAVIGATION_KEYS.map((routeKey) => ({
    key: `static:${routeKey}`,
    ...COMPILED_ROUTE_TABLE[routeKey],
  }));
}

export function resolveUiContributions(
  contributions: readonly UiContributionView[],
  permissions: readonly string[],
): UiContributionResolution {
  const declared: NavigationLink[] = [];
  const unknown = new Set<string>();
  const granted = new Set(permissions);
  for (const contribution of contributions) {
    if (contribution.kind !== NAVIGATION_KIND) continue;
    if (!Object.prototype.hasOwnProperty.call(COMPILED_ROUTE_TABLE, contribution.routeKey)) {
      unknown.add(contribution.routeKey);
      continue;
    }
    if (!granted.has(contribution.permission)) continue;
    const route = COMPILED_ROUTE_TABLE[contribution.routeKey];
    declared.push({
      key: `contribution:${contribution.moduleId}:${contribution.id}`,
      path: route.path,
      titleKey: route.titleKey,
    });
  }
  return { declared, unknownRouteKeys: [...unknown].sort() };
}

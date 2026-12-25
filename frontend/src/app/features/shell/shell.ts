import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { SessionService } from '../../core/auth/session.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { InventoryService } from '../../core/inventory/inventory.service';
import { ScopeService } from '../../core/scope/scope.service';
import {
  NavigationLink,
  resolveUiContributions,
  staticNavigation,
} from '../../core/ui/ui-contributions';
import { ButtonComponent } from '../../ui/button/button';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TranslatePipe, ButtonComponent],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
})
export class Shell {
  private readonly session = inject(SessionService);
  private readonly scope = inject(ScopeService);
  private readonly router = inject(Router);
  private readonly i18n = inject(I18nService);
  private readonly inventoryStore = inject(InventoryService);

  readonly profile = this.session.profile;
  readonly activeScope = this.scope.scope;
  readonly loggingOut = signal(false);
  private reportedIgnoredKeys = '';

  private readonly resolution = computed(() =>
    resolveUiContributions(
      this.inventoryStore.inventory()?.uiContributions ?? [],
      this.activeScope()?.permissions ?? [],
    ),
  );
  readonly navigation = computed<NavigationLink[]>(() => [
    ...staticNavigation(),
    ...this.resolution().declared,
  ]);
  readonly ignoredRouteKeys = computed(() => this.resolution().unknownRouteKeys);

  constructor() {
    effect(() => {
      const ignored = this.ignoredRouteKeys();
      const signature = ignored.join('\n');
      if (signature === this.reportedIgnoredKeys) return;
      this.reportedIgnoredKeys = signature;
      if (ignored.length > 0) {
        console.warn('ui-contribution: ignored unknown route keys', ignored);
      }
    });
    effect(() => {
      this.activeScope();
      untracked(() => this.inventoryStore.ensureLoaded());
    });
  }

  scopeLabel(): string {
    const scope = this.activeScope();
    if (!scope) return this.i18n.instant('common.noActiveScope');
    return scope.companyName ? `${scope.tenantName} — ${scope.companyName}` : scope.tenantName;
  }

  logout(): void {
    if (this.loggingOut()) return;
    this.loggingOut.set(true);
    void this.session
      .logout()
      .then(() => {
        this.scope.clear();
        return this.router.navigateByUrl('/login');
      })
      .finally(() => this.loggingOut.set(false));
  }
}

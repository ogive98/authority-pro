import { Component, computed, effect, inject } from '@angular/core';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { SessionService } from '../../core/auth/session.service';
import { ScopeService } from '../../core/scope/scope.service';
import { ButtonComponent } from '../../ui/button/button';
import { StatusComponent } from '../../ui/status/status';

@Component({
  selector: 'app-tenants-page',
  imports: [TranslatePipe, ButtonComponent, StatusComponent],
  templateUrl: './tenants.html',
  styleUrl: './tenants.css',
})
export class TenantsPage {
  private readonly session = inject(SessionService);
  private readonly scope = inject(ScopeService);
  private readonly router = inject(Router);

  readonly profile = this.session.profile;
  readonly status = this.scope.status;
  readonly failure = this.scope.failure;
  readonly activeScope = this.scope.scope;
  readonly statusMessage = computed(() => {
    switch (this.scope.status()) {
      case 'loading':
        return 'tenants.status.loading';
      case 'denied':
        return 'tenants.status.denied';
      case 'invalid':
        return 'tenants.status.invalid';
      case 'unavailable':
        return 'tenants.status.unavailable';
      case 'network':
        return 'tenants.status.network';
      default:
        return '';
    }
  });
  readonly busy = computed(() => this.scope.status() === 'loading');

  constructor() {
    effect(() => {
      if (this.scope.status() === 'ready' && this.scope.scope()) {
        void this.router.navigateByUrl('/app/overview');
      }
      if (this.scope.status() === 'authentication') {
        void this.router.navigateByUrl('/login');
      }
    });
  }

  choose(tenantId: string, companyId?: string): void {
    this.scope.select({ tenantId, companyId });
  }
}

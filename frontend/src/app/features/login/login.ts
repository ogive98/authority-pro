import { Component, ElementRef, effect, inject, signal, viewChild } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ApiFailure } from '../../core/api/problem';
import { SessionService } from '../../core/auth/session.service';
import { TranslationKey } from '../../core/i18n/catalog';
import { ButtonComponent } from '../../ui/button/button';
import { StatusComponent } from '../../ui/status/status';

const OIDC_ERRORS = new Set([
  'state',
  'expired',
  'provider',
  'unlinked',
  'locked',
  'conflict',
  'unavailable',
  'disabled',
]);

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, TranslatePipe, ButtonComponent, StatusComponent],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class LoginPage {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly alert = viewChild('alert', { read: ElementRef });

  readonly form = inject(FormBuilder).nonNullable.group({
    login: ['', [Validators.required, Validators.maxLength(200)]],
    password: ['', [Validators.required, Validators.maxLength(256)]],
  });
  readonly submitting = signal(false);
  readonly failure = signal<ApiFailure | null>(null);
  readonly showPassword = signal(false);
  readonly sessionState = this.session.state;
  readonly oidcAvailable = signal(false);
  readonly oidcError = signal<string | null>(null);

  constructor() {
    const requested = this.route.snapshot.queryParamMap.get('oidcError');
    if (requested && OIDC_ERRORS.has(requested)) this.oidcError.set(requested);
    void this.session
      .oidcAvailable()
      .then((available) => this.oidcAvailable.set(available === true))
      .catch(() => this.oidcAvailable.set(false));
    effect(() => {
      const alert = this.alert();
      if (alert && this.failure()) alert.nativeElement.focus({ preventScroll: true });
    });
  }

  submit(): void {
    if (this.submitting()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    const { login, password } = this.form.getRawValue();
    void this.session.login(login, password).then((result) => {
      this.submitting.set(false);
      if (result.ok) {
        void this.router.navigateByUrl(this.returnUrl());
        return;
      }
      this.failure.set(result.failure);
    });
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  startOidc(): void {
    if (this.submitting()) return;
    this.session.oidcStart(this.returnUrl());
  }

  oidcErrorKey(code: string): TranslationKey {
    return `login.oidcErrors.${code}` as TranslationKey;
  }

  failureKey(failure: ApiFailure): string {
    return failure.kind === 'denied' && failure.code === 'CSRF_REJECTED'
      ? 'errors.csrf'
      : `errors.${failure.kind}`;
  }

  private returnUrl(): string {
    const requested = this.route.snapshot.queryParamMap.get('returnUrl');
    return requested && /^\/app(\/|$)/.test(requested) ? requested : '/app/tenants';
  }
}

import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LoginResult, SessionService } from '../../core/auth/session.service';
import { initI18nTesting, provideI18nTesting } from '../../core/i18n/i18n.testing';
import { LoginPage } from './login';

function sessionStub(
  login: (login: string, password: string) => Promise<LoginResult>,
  oidcAvailable = false,
) {
  return {
    state: signal<'anonymous' | 'unavailable' | 'denied'>('anonymous'),
    profile: signal(null),
    login: vi.fn(login),
    logout: vi.fn(async () => undefined),
    restore: vi.fn(async () => false),
    oidcAvailable: vi.fn(async () => oidcAvailable),
    oidcStart: vi.fn(),
  };
}

async function render(
  login: (login: string, password: string) => Promise<LoginResult>,
  options: { returnUrl?: string; oidcError?: string; oidcAvailable?: boolean } = {},
) {
  const session = sessionStub(login, options.oidcAvailable ?? false);
  const params: Record<string, string> = {};
  if (options.returnUrl) params['returnUrl'] = options.returnUrl;
  if (options.oidcError) params['oidcError'] = options.oidcError;
  const queryParamMap = convertToParamMap(params);
  await TestBed.configureTestingModule({
    imports: [LoginPage],
    providers: [
      provideRouter([]),
      ...provideI18nTesting(),
      { provide: SessionService, useValue: session },
      { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap } } },
    ],
  }).compileComponents();
  initI18nTesting();
  const fixture = TestBed.createComponent(LoginPage);
  fixture.detectChanges();
  return { fixture, session, component: fixture.componentInstance };
}

describe('LoginPage', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('does not submit an invalid form', async () => {
    const { component, session } = await render(async () => ({ ok: true }));
    component.submit();
    expect(session.login).not.toHaveBeenCalled();
    expect(component.form.controls.login.touched).toBe(true);
    expect(component.form.controls.password.touched).toBe(true);
  });

  it('shows the generic failure for refused credentials', async () => {
    const { fixture, component } = await render(async () => ({
      ok: false,
      failure: {
        kind: 'authentication',
        status: 401,
        code: 'AUTHENTICATION_REQUIRED',
        traceId: 'abc123',
        message: 'La session n’est pas valide. Reconnectez-vous.',
      },
    }));
    component.form.setValue({ login: 'operator', password: 'wrong' });
    component.submit();
    await fixture.whenStable();
    fixture.detectChanges();
    const alert = fixture.nativeElement.querySelector('[role="alert"]') as HTMLElement;
    expect(alert.textContent).toContain('La session n’est pas valide');
    expect(alert.textContent).toContain('abc123');
    expect(component.submitting()).toBe(false);
  });

  it('shows throttling as a distinct message', async () => {
    const { fixture, component } = await render(async () => ({
      ok: false,
      failure: {
        kind: 'throttled',
        status: 429,
        code: 'AUTHENTICATION_THROTTLED',
        traceId: null,
        message: 'Trop de tentatives. Réessayez dans un instant.',
      },
    }));
    component.form.setValue({ login: 'operator', password: 'wrong' });
    component.submit();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Trop de tentatives');
  });

  it('moves focus to the failure alert once it is rendered', async () => {
    const { fixture, component } = await render(async () => ({
      ok: false,
      failure: {
        kind: 'unavailable',
        status: 503,
        code: 'ACCESS_UNAVAILABLE',
        traceId: null,
        message: 'Le service est indisponible.',
      },
    }));
    component.form.setValue({ login: 'operator', password: 'wrong' });
    component.submit();
    await fixture.whenStable();
    fixture.detectChanges();
    const alert = fixture.nativeElement.querySelector('[role="alert"]') as HTMLElement;
    expect(alert).not.toBeNull();
    expect(document.activeElement).toBe(alert);
  });

  it('prevents a double submission', async () => {
    let settle: (value: LoginResult) => void = () => undefined;
    const pending = new Promise<LoginResult>((resolve) => {
      settle = resolve;
    });
    const { component, session } = await render(() => pending);
    component.form.setValue({ login: 'operator', password: 'secret' });
    component.submit();
    component.submit();
    expect(session.login).toHaveBeenCalledTimes(1);
    settle({
      ok: false,
      failure: { kind: 'unavailable', status: 503, code: null, traceId: null, message: 'x' },
    });
    await Promise.resolve();
  });

  it('toggles password visibility from the button without submitting', async () => {
    const { fixture, session } = await render(async () => ({ ok: true }));
    const element = fixture.nativeElement as HTMLElement;
    const input = element.querySelector('#password') as HTMLInputElement;
    const toggle = element.querySelector('.password-row button') as HTMLButtonElement;
    expect(input.type).toBe('password');
    toggle.click();
    fixture.detectChanges();
    expect(input.type).toBe('text');
    toggle.click();
    fixture.detectChanges();
    expect(input.type).toBe('password');
    expect(session.login).not.toHaveBeenCalled();
  });

  it('submits the form through the DOM and redirects to an in-app return URL', async () => {
    const { fixture, component, session } = await render(async () => ({ ok: true }), {
      returnUrl: '/app/inventory',
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    component.form.setValue({ login: 'operator', password: 'secret' });
    fixture.detectChanges();
    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();
    expect(session.login).toHaveBeenCalledWith('operator', 'secret');
    expect(navigate).toHaveBeenCalledWith('/app/inventory');
  });

  it('falls back to the tenants screen for an external return URL', async () => {
    const { component } = await render(async () => ({ ok: true }), {
      returnUrl: 'https://example.invalid/app',
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    component.form.setValue({ login: 'operator', password: 'secret' });
    component.submit();
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(navigate).toHaveBeenCalledWith('/app/tenants');
  });

  it('hides the Control Center button when federation is unavailable', async () => {
    const { fixture, session } = await render(async () => ({ ok: true }));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(session.oidcAvailable).toHaveBeenCalledTimes(1);
    expect(fixture.nativeElement.textContent).not.toContain('Authority Control Center');
  });

  it('starts Control Center sign-in with the sanitized return URL when available', async () => {
    const { fixture, session } = await render(async () => ({ ok: true }), {
      returnUrl: '/app/inventory',
      oidcAvailable: true,
    });
    await fixture.whenStable();
    fixture.detectChanges();
    const button = Array.from(
      fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>,
    ).find((candidate) => candidate.textContent?.includes('Authority Control Center'));
    expect(button).toBeDefined();
    button?.click();
    expect(session.oidcStart).toHaveBeenCalledWith('/app/inventory');
    expect(session.login).not.toHaveBeenCalled();
  });

  it('shows the mapped notice for a whitelisted OIDC error code', async () => {
    const { fixture } = await render(async () => ({ ok: true }), {
      oidcError: 'unlinked',
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Aucun compte Authority Pro actif');
  });

  it('ignores an unknown OIDC error code', async () => {
    const { fixture } = await render(async () => ({ ok: true }), {
      oidcError: 'raw-provider-detail',
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).not.toContain('raw-provider-detail');
  });

  it('falls back to the tenants screen for a lookalike return URL prefix', async () => {
    const { component } = await render(async () => ({ ok: true }), {
      returnUrl: '/apple',
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    component.form.setValue({ login: 'operator', password: 'secret' });
    component.submit();
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(navigate).toHaveBeenCalledWith('/app/tenants');
  });
});

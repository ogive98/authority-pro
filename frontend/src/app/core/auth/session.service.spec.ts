import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it, beforeEach, afterEach } from 'vitest';
import { OwnProfile } from '../models';
import { oidcStartUrl, SessionService } from './session.service';

const profile: OwnProfile = {
  userId: '11111111-1111-4111-8111-111111111111',
  displayName: 'Opérateur',
  login: 'operator',
  memberships: [],
};

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

describe('SessionService', () => {
  let service: SessionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SessionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('restores an authenticated profile', async () => {
    const restored = service.restore();
    http.expectOne('/api/v1/auth/me').flush(profile);
    await expect(restored).resolves.toBe(true);
    expect(service.state()).toBe('authenticated');
    expect(service.profile()?.displayName).toBe('Opérateur');
  });

  it('treats 401 as anonymous', async () => {
    const restored = service.restore();
    http
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'AUTHENTICATION_REQUIRED' }, { status: 401, statusText: 'Unauthorized' });
    await expect(restored).resolves.toBe(false);
    expect(service.state()).toBe('anonymous');
  });

  it('does not treat 403 as a logout', async () => {
    const restored = service.restore();
    http
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'AUTHORIZATION_DENIED' }, { status: 403, statusText: 'Forbidden' });
    await expect(restored).resolves.toBe(false);
    expect(service.state()).toBe('denied');
  });

  it('treats the skeleton boundary ACCESS_DENIED as an unavailable auth surface', async () => {
    const restored = service.restore();
    http
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'ACCESS_DENIED' }, { status: 403, statusText: 'Forbidden' });
    await expect(restored).resolves.toBe(false);
    expect(service.state()).toBe('unavailable');
  });

  it('reports 503 as unavailable', async () => {
    const restored = service.restore();
    http
      .expectOne('/api/v1/auth/me')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    await expect(restored).resolves.toBe(false);
    expect(service.state()).toBe('unavailable');
  });

  it('requests CSRF, then login, then the profile', async () => {
    const result = service.login('operator', 'secret');
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    const login = http.expectOne('/api/v1/auth/login');
    expect(login.request.body).toEqual({ login: 'operator', password: 'secret' });
    login.flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http.expectOne('/api/v1/auth/me').flush(profile);
    await expect(result).resolves.toEqual({ ok: true });
    expect(service.state()).toBe('authenticated');
  });

  it('maps a refused login to an authentication failure', async () => {
    const result = service.login('operator', 'wrong');
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/login')
      .flush({ code: 'AUTHENTICATION_REQUIRED' }, { status: 401, statusText: 'Unauthorized' });
    const value = await result;
    expect(value.ok).toBe(false);
    if (!value.ok) expect(value.failure.kind).toBe('authentication');
    expect(service.state()).toBe('anonymous');
  });

  it('maps throttling to a throttled failure', async () => {
    const result = service.login('operator', 'wrong');
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/login')
      .flush(
        { code: 'AUTHENTICATION_THROTTLED' },
        { status: 429, statusText: 'Too Many Requests' },
      );
    const value = await result;
    expect(value.ok).toBe(false);
    if (!value.ok) expect(value.failure.kind).toBe('throttled');
  });

  it('reports whether Control Center federation is available', async () => {
    const available = service.oidcAvailable();
    http.expectOne('/api/v1/auth/oidc/availability').flush({ enabled: true });
    await expect(available).resolves.toBe(true);
    const disabled = service.oidcAvailable();
    http
      .expectOne('/api/v1/auth/oidc/availability')
      .flush({ enabled: false }, { status: 200, statusText: 'OK' });
    await expect(disabled).resolves.toBe(false);
    const failing = service.oidcAvailable();
    http
      .expectOne('/api/v1/auth/oidc/availability')
      .flush({ code: 'OIDC_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    await expect(failing).resolves.toBe(false);
  });

  it('builds the OIDC start URL only for in-app return paths', () => {
    expect(oidcStartUrl('/app/tenants?tab=users')).toBe(
      '/api/v1/auth/oidc/start?returnUrl=%2Fapp%2Ftenants%3Ftab%3Dusers',
    );
    expect(oidcStartUrl(null)).toBe('/api/v1/auth/oidc/start?returnUrl=%2Fapp%2Ftenants');
    expect(oidcStartUrl('https://evil.example.test/app')).toBe(
      '/api/v1/auth/oidc/start?returnUrl=%2Fapp%2Ftenants',
    );
    expect(oidcStartUrl('/apple')).toBe('/api/v1/auth/oidc/start?returnUrl=%2Fapp%2Ftenants');
  });

  it('clears the local session on logout even when the service fails', async () => {
    service.clear();
    const logout = service.logout();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/logout')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    await logout;
    expect(service.state()).toBe('anonymous');
  });

  it('revokes the other sessions and returns the count', async () => {
    const revocation = service.revokeOtherSessions();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http.expectOne('/api/v1/auth/sessions/revoke-others').flush({ revoked: 2 });
    await expect(revocation).resolves.toEqual({ ok: true, revoked: 2 });
  });

  it('lists the sessions returned by the service', async () => {
    const sessions = [
      {
        reference: 'a'.repeat(64),
        created: '2026-11-23T10:00:00Z',
        lastAccessed: '2026-11-23T10:30:00Z',
        current: true,
      },
    ];
    const listing = service.listSessions();
    http.expectOne('/api/v1/auth/sessions').flush({ sessions });
    await expect(listing).resolves.toEqual({ ok: true, sessions });
  });

  it('reports a session listing failure', async () => {
    const listing = service.listSessions();
    http
      .expectOne('/api/v1/auth/sessions')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    const value = await listing;
    expect(value.ok).toBe(false);
    if (!value.ok) expect(value.failure.status).toBe(503);
  });

  it('revokes one session by its opaque reference', async () => {
    const revocation = service.revokeSession('a'.repeat(64));
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    const request = http.expectOne('/api/v1/auth/sessions/revoke');
    expect(request.request.body).toEqual({ reference: 'a'.repeat(64) });
    request.flush({ revoked: 1 });
    await expect(revocation).resolves.toEqual({ ok: true });
  });

  it('distinguishes the current session from a missing one', async () => {
    const current = service.revokeSession('a'.repeat(64));
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke')
      .flush({ code: 'SESSION_CURRENT' }, { status: 409, statusText: 'Conflict' });
    const currentValue = await current;
    expect(currentValue.ok).toBe(false);
    if (!currentValue.ok) expect(currentValue.reason).toBe('current');

    const missing = service.revokeSession('b'.repeat(64));
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke')
      .flush({ code: 'SESSION_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    const missingValue = await missing;
    expect(missingValue.ok).toBe(false);
    if (!missingValue.ok) expect(missingValue.reason).toBe('missing');
  });

  it('reports a revocation failure without touching the local session', async () => {
    const revocation = service.revokeOtherSessions();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke-others')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    const value = await revocation;
    expect(value.ok).toBe(false);
    if (!value.ok) expect(value.failure.status).toBe(503);
    expect(service.state()).toBe('unknown');
  });
});

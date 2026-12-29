import { HttpClient } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiFailure, toFailure } from '../api/problem';
import { OwnProfile } from '../models';

export type SessionState = 'unknown' | 'anonymous' | 'authenticated' | 'denied' | 'unavailable';

export type LoginResult = { ok: true } | { ok: false; failure: ApiFailure };

export type RevocationResult = { ok: true; revoked: number } | { ok: false; failure: ApiFailure };

export interface SessionSummary {
  reference: string;
  created: string;
  lastAccessed: string;
  current: boolean;
}

export type SessionListResult =
  { ok: true; sessions: SessionSummary[] } | { ok: false; failure: ApiFailure };

export type SessionRevokeResult =
  { ok: true } | { ok: false; reason: 'current' | 'missing' | 'failed'; failure: ApiFailure };

type ProfileRead = { ok: true; profile: OwnProfile } | { ok: false; failure: ApiFailure };

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly stateSignal = signal<SessionState>('unknown');
  private readonly profileSignal = signal<OwnProfile | null>(null);
  private restorePromise: Promise<boolean> | null = null;
  private generation = 0;

  readonly state = this.stateSignal.asReadonly();
  readonly profile = this.profileSignal.asReadonly();

  constructor(private readonly http: HttpClient) {}

  restore(): Promise<boolean> {
    if (this.stateSignal() === 'authenticated' && this.profileSignal()) {
      return Promise.resolve(true);
    }
    if (this.restorePromise) return this.restorePromise;
    const generation = this.generation;
    this.restorePromise = (async () => {
      const read = await this.readProfile();
      if (generation !== this.generation) return false;
      if (read.ok) {
        this.profileSignal.set(read.profile);
        this.stateSignal.set('authenticated');
        return true;
      }
      this.profileSignal.set(null);
      this.stateSignal.set(stateForFailure(read.failure));
      return false;
    })().finally(() => {
      this.restorePromise = null;
    });
    return this.restorePromise;
  }

  async login(login: string, password: string): Promise<LoginResult> {
    const generation = this.generation;
    try {
      await this.ensureCsrf();
      await firstValueFrom(this.http.post<void>('/api/v1/auth/login', { login, password }));
    } catch (error) {
      const failure = toFailure(error);
      if (failure.status === 401 || failure.status === 429) {
        this.profileSignal.set(null);
        this.stateSignal.set('anonymous');
      } else if (failure.status === 503 || failure.kind === 'network') {
        this.stateSignal.set('unavailable');
      }
      return { ok: false, failure };
    }
    const read = await this.readProfile();
    if (generation !== this.generation) {
      return {
        ok: false,
        failure: {
          kind: 'unknown',
          status: 0,
          code: null,
          traceId: null,
          message: 'La connexion a été interrompue.',
        },
      };
    }
    if (!read.ok) {
      this.profileSignal.set(null);
      this.stateSignal.set(stateForFailure(read.failure));
      return read;
    }
    this.profileSignal.set(read.profile);
    this.stateSignal.set('authenticated');
    return { ok: true };
  }

  async oidcAvailable(): Promise<boolean> {
    try {
      const result = await firstValueFrom(
        this.http.get<{ enabled: boolean }>('/api/v1/auth/oidc/availability'),
      );
      return result.enabled === true;
    } catch {
      return false;
    }
  }

  oidcStart(returnUrl: string | null): void {
    window.location.assign(oidcStartUrl(returnUrl));
  }

  async logout(): Promise<void> {
    try {
      await this.ensureCsrf();
      await firstValueFrom(this.http.post<void>('/api/v1/auth/logout', null));
    } catch {
      // The local session is cleared even when the store cannot confirm the invalidation.
    } finally {
      this.clear();
    }
  }

  async revokeOtherSessions(): Promise<RevocationResult> {
    try {
      await this.ensureCsrf();
      const result = await firstValueFrom(
        this.http.post<{ revoked: number }>('/api/v1/auth/sessions/revoke-others', null),
      );
      return { ok: true, revoked: result.revoked };
    } catch (error) {
      return { ok: false, failure: toFailure(error) };
    }
  }

  async listSessions(): Promise<SessionListResult> {
    try {
      const result = await firstValueFrom(
        this.http.get<{ sessions: SessionSummary[] }>('/api/v1/auth/sessions'),
      );
      return { ok: true, sessions: result.sessions };
    } catch (error) {
      return { ok: false, failure: toFailure(error) };
    }
  }

  async revokeSession(reference: string): Promise<SessionRevokeResult> {
    try {
      await this.ensureCsrf();
      await firstValueFrom(this.http.post<void>('/api/v1/auth/sessions/revoke', { reference }));
      return { ok: true };
    } catch (error) {
      const failure = toFailure(error);
      if (failure.status === 409) return { ok: false, reason: 'current', failure };
      if (failure.status === 404) return { ok: false, reason: 'missing', failure };
      return { ok: false, reason: 'failed', failure };
    }
  }

  clear(): void {
    this.generation += 1;
    this.restorePromise = null;
    this.profileSignal.set(null);
    this.stateSignal.set('anonymous');
  }

  private async readProfile(): Promise<ProfileRead> {
    try {
      const profile = await firstValueFrom(this.http.get<OwnProfile>('/api/v1/auth/me'));
      return { ok: true, profile };
    } catch (error) {
      return { ok: false, failure: toFailure(error) };
    }
  }

  private async ensureCsrf(): Promise<void> {
    await firstValueFrom(this.http.get('/api/v1/auth/csrf', { observe: 'response' }));
  }
}

export function oidcStartUrl(returnUrl: string | null | undefined): string {
  const safe = returnUrl && /^\/app(\/|$)/.test(returnUrl) ? returnUrl : '/app/tenants';
  return `/api/v1/auth/oidc/start?returnUrl=${encodeURIComponent(safe)}`;
}

function stateForFailure(failure: ApiFailure): SessionState {
  if (failure.status === 401) return 'anonymous';
  // The closed skeleton boundary answers every non-probe route with ACCESS_DENIED; that is a
  // service that is not serving the auth surface, not a refusal of this browser's session.
  if (failure.status === 403 && failure.code !== 'ACCESS_DENIED') return 'denied';
  return 'unavailable';
}

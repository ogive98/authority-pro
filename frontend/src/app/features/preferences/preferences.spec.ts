import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it } from 'vitest';
import { initI18nTesting, provideI18nTesting } from '../../core/i18n/i18n.testing';
import { PreferencesService } from '../../core/preferences/preferences.service';
import { PreferencesPage } from './preferences';

function render(sessions: unknown[] = []) {
  TestBed.configureTestingModule({
    imports: [PreferencesPage],
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      ...provideI18nTesting(),
    ],
  });
  initI18nTesting();
  const fixture = TestBed.createComponent(PreferencesPage);
  fixture.detectChanges();
  TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/sessions').flush({ sessions });
  return fixture;
}

const otherSession = {
  reference: 'b'.repeat(64),
  created: '2026-11-23T09:00:00Z',
  lastAccessed: '2026-11-23T09:30:00Z',
  current: false,
};

const currentSession = {
  reference: 'a'.repeat(64),
  created: '2026-11-23T10:00:00Z',
  lastAccessed: '2026-11-23T10:30:00Z',
  current: true,
};

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

function radio(element: HTMLElement, name: string, value: string): HTMLInputElement {
  return element.querySelector(`input[name="${name}"][value="${value}"]`) as HTMLInputElement;
}

describe('PreferencesPage', () => {
  beforeEach(() => {
    TestBed.resetTestingModule();
    globalThis.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-density');
    document.documentElement.removeAttribute('lang');
    document.documentElement.removeAttribute('dir');
  });

  it('reflects the current preferences', () => {
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    expect(radio(element, 'theme', 'dark').checked).toBe(true);
    expect(radio(element, 'theme', 'light').checked).toBe(false);
    expect(radio(element, 'density', 'comfortable').checked).toBe(true);
    expect(radio(element, 'language', 'fr').checked).toBe(true);
    expect(element.textContent).toContain('ne confèrent aucun droit');
    expect(element.textContent).toContain('Thème sombre, densité confortable, langue français');
  });

  it('applies the light theme immediately and persists it', () => {
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    const light = radio(element, 'theme', 'light');
    light.checked = true;
    light.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(document.documentElement.dataset['theme']).toBe('light');
    expect(TestBed.inject(PreferencesService).theme()).toBe('light');
    expect(element.textContent).toContain('Thème clair, densité confortable');
    expect(globalThis.localStorage.getItem('authority.pro.preferences')).toContain(
      '"theme":"light"',
    );
  });

  it('applies the compact density immediately', () => {
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    const compact = radio(element, 'density', 'compact');
    compact.checked = true;
    compact.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(document.documentElement.dataset['density']).toBe('compact');
    expect(TestBed.inject(PreferencesService).density()).toBe('compact');
    expect(element.textContent).toContain('densité compacte');
  });

  it('switches back to the dark theme and comfortable density from the DOM', () => {
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    const light = radio(element, 'theme', 'light');
    light.checked = true;
    light.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const dark = radio(element, 'theme', 'dark');
    dark.checked = true;
    dark.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const compact = radio(element, 'density', 'compact');
    compact.checked = true;
    compact.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const comfortable = radio(element, 'density', 'comfortable');
    comfortable.checked = true;
    comfortable.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(document.documentElement.dataset['density']).toBe('comfortable');
    expect(TestBed.inject(PreferencesService).theme()).toBe('dark');
    expect(TestBed.inject(PreferencesService).density()).toBe('comfortable');
    expect(element.textContent).toContain('Thème sombre, densité confortable');
  });

  it('reports an unavailable session list and reloads it with the retry button', async () => {
    TestBed.configureTestingModule({
      imports: [PreferencesPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        ...provideI18nTesting(),
      ],
    });
    initI18nTesting();
    const fixture = TestBed.createComponent(PreferencesPage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http
      .expectOne('/api/v1/auth/sessions')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    await tick();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('La liste des sessions est indisponible.');
    const retry = Array.from(element.querySelectorAll('button')).find(
      (button) => (button as HTMLElement).textContent?.trim() === 'Réessayer',
    ) as HTMLButtonElement | undefined;
    expect(retry).toBeDefined();
    retry?.click();
    http.expectOne('/api/v1/auth/sessions').flush({ sessions: [currentSession] });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Session courante');
    expect(element.textContent).not.toContain('La liste des sessions est indisponible.');
  });

  it('switches the language, direction and copy immediately', () => {
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    const arabic = radio(element, 'language', 'ar');
    arabic.checked = true;
    arabic.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(TestBed.inject(PreferencesService).language()).toBe('ar');
    expect(document.documentElement.lang).toBe('ar');
    expect(document.documentElement.dir).toBe('rtl');
    expect(element.textContent).toContain('التفضيلات');
    expect(globalThis.localStorage.getItem('authority.pro.preferences')).toContain(
      '"language":"ar"',
    );
  });

  it('returns to a left-to-right layout when switching back to French', () => {
    globalThis.localStorage.setItem(
      'authority.pro.preferences',
      JSON.stringify({ theme: 'dark', density: 'comfortable', language: 'ar' }),
    );
    const fixture = render();
    const element = fixture.nativeElement as HTMLElement;
    expect(document.documentElement.dir).toBe('rtl');
    const french = radio(element, 'language', 'fr');
    french.checked = true;
    french.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(document.documentElement.lang).toBe('fr');
    expect(document.documentElement.dir).toBe('ltr');
    expect(element.textContent).toContain('Préférences');
  });

  it('revokes the other sessions and reports the count', async () => {
    const fixture = render();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    const button = element.querySelector('.revoke-others button') as HTMLButtonElement;
    button.click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http.expectOne('/api/v1/auth/sessions/revoke-others').flush({ revoked: 2 });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Sessions fermées : 2');
  });

  it('reports when no other session was open', async () => {
    const fixture = render();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('.revoke-others button') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http.expectOne('/api/v1/auth/sessions/revoke-others').flush({ revoked: 0 });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Aucune autre session n’était ouverte');
  });

  it('lists the open sessions and marks the current one', async () => {
    const fixture = render([currentSession, otherSession]);
    await tick();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Session courante');
    expect(element.textContent).toContain('Autre session');
    const actions = element.querySelectorAll('.session-action button');
    expect(actions).toHaveLength(1);
  });

  it('revokes one session and refreshes the list', async () => {
    const fixture = render([currentSession, otherSession]);
    await tick();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('.session-action button') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    const revoke = http.expectOne('/api/v1/auth/sessions/revoke');
    expect(revoke.request.body).toEqual({ reference: otherSession.reference });
    revoke.flush({ revoked: 1 });
    await tick();
    http.expectOne('/api/v1/auth/sessions').flush({ sessions: [currentSession] });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Session fermée.');
    expect(element.textContent).not.toContain('Autre session');
  });

  it('explains that the current session cannot be closed from the list', async () => {
    const fixture = render([currentSession, otherSession]);
    await tick();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('.session-action button') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke')
      .flush({ code: 'SESSION_CURRENT' }, { status: 409, statusText: 'Conflict' });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('La session courante reste ouverte.');
  });

  it('reports a lost session and reloads the list', async () => {
    const fixture = render([currentSession, otherSession]);
    await tick();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('.session-action button') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke')
      .flush({ code: 'SESSION_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });
    await tick();
    http.expectOne('/api/v1/auth/sessions').flush({ sessions: [currentSession] });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Cette session n’existe plus.');
  });

  it('reports a revocation failure', async () => {
    const fixture = render();
    const http = TestBed.inject(HttpTestingController);
    const element = fixture.nativeElement as HTMLElement;
    (element.querySelector('.revoke-others button') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne('/api/v1/auth/csrf').flush(null, { status: 204, statusText: 'No Content' });
    await tick();
    http
      .expectOne('/api/v1/auth/sessions/revoke-others')
      .flush({ code: 'SESSION_STORE_UNAVAILABLE' }, { status: 503, statusText: 'Unavailable' });
    await tick();
    fixture.detectChanges();
    expect(element.textContent).toContain('Révocation impossible');
  });
});

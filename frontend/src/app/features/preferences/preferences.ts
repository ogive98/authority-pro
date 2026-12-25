import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { TranslationKey } from '../../core/i18n/catalog';
import { I18nService } from '../../core/i18n/i18n.service';
import { LANGUAGES, Language } from '../../core/i18n/languages';
import { SessionService, SessionSummary } from '../../core/auth/session.service';
import {
  DensityPreference,
  PreferencesService,
  ThemePreference,
} from '../../core/preferences/preferences.service';
import { ButtonComponent } from '../../ui/button/button';
import { StatusComponent } from '../../ui/status/status';

type RevocationState = 'idle' | 'working' | 'done' | 'none' | 'failed';
type SessionListState = 'loading' | 'ready' | 'failed';
type SessionFeedback = 'revoked' | 'current' | 'missing' | 'failed' | null;

@Component({
  selector: 'app-preferences-page',
  imports: [TranslatePipe, ButtonComponent, StatusComponent],
  templateUrl: './preferences.html',
  styleUrl: './preferences.css',
})
export class PreferencesPage implements OnInit {
  private readonly preferences = inject(PreferencesService);
  private readonly i18n = inject(I18nService);
  private readonly sessions = inject(SessionService);

  readonly languages = LANGUAGES;
  readonly theme = this.preferences.theme;
  readonly density = this.preferences.density;
  readonly language = this.preferences.language;
  readonly revocation = signal<RevocationState>('idle');
  readonly revokedCount = signal(0);
  readonly sessionListState = signal<SessionListState>('loading');
  readonly activeSessions = signal<SessionSummary[]>([]);
  readonly revokingSession = signal<string | null>(null);
  readonly sessionFeedback = signal<SessionFeedback>(null);
  readonly summary = computed(() => {
    const theme =
      this.theme() === 'light' ? 'preferences.themeNames.light' : 'preferences.themeNames.dark';
    const density =
      this.density() === 'compact'
        ? 'preferences.densityNames.compact'
        : 'preferences.densityNames.comfortable';
    const language = `preferences.languageNames.${this.language()}` as TranslationKey;
    return this.i18n.instant('preferences.summary', {
      theme: this.i18n.instant(theme),
      density: this.i18n.instant(density),
      language: this.i18n.instant(language),
    });
  });

  ngOnInit(): void {
    void this.loadSessions();
  }

  async loadSessions(): Promise<void> {
    this.sessionListState.set('loading');
    const result = await this.sessions.listSessions();
    if (!result.ok) {
      this.sessionListState.set('failed');
      return;
    }
    this.activeSessions.set(result.sessions);
    this.sessionListState.set('ready');
  }

  async revokeSession(reference: string): Promise<void> {
    if (this.revokingSession() !== null) return;
    this.revokingSession.set(reference);
    this.sessionFeedback.set(null);
    const result = await this.sessions.revokeSession(reference);
    this.revokingSession.set(null);
    if (result.ok) {
      this.sessionFeedback.set('revoked');
      await this.loadSessions();
      return;
    }
    if (result.reason === 'current') {
      this.sessionFeedback.set('current');
      return;
    }
    if (result.reason === 'missing') {
      this.sessionFeedback.set('missing');
      await this.loadSessions();
      return;
    }
    this.sessionFeedback.set('failed');
  }

  formatDate(value: string): string {
    return new Intl.DateTimeFormat(this.i18n.locale(), {
      dateStyle: 'short',
      timeStyle: 'short',
    }).format(new Date(value));
  }

  setTheme(theme: ThemePreference): void {
    this.preferences.setTheme(theme);
  }

  setDensity(density: DensityPreference): void {
    this.preferences.setDensity(density);
  }

  setLanguage(language: Language): void {
    this.preferences.setLanguage(language);
  }

  async revokeOtherSessions(): Promise<void> {
    if (this.revocation() === 'working') return;
    this.revocation.set('working');
    const result = await this.sessions.revokeOtherSessions();
    if (!result.ok) {
      this.revocation.set('failed');
      return;
    }
    this.revokedCount.set(result.revoked);
    this.revocation.set(result.revoked > 0 ? 'done' : 'none');
    await this.loadSessions();
  }
}

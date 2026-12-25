import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { StatusComponent, StatusTone } from './status';

@Component({
  imports: [StatusComponent],
  template: `<app-status [tone]="tone" role="status">État lisible</app-status>`,
})
class StatusHost {
  tone: StatusTone = 'neutral';
}

function renderStatus(tone: StatusTone) {
  TestBed.configureTestingModule({ imports: [StatusHost] });
  const fixture = TestBed.createComponent(StatusHost);
  fixture.componentInstance.tone = tone;
  fixture.detectChanges();
  return fixture.nativeElement.querySelector('app-status') as HTMLElement;
}

describe('StatusComponent', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('renders the projected text next to a decorative glyph and exposes the tone', () => {
    const element = renderStatus('neutral');
    expect(element.getAttribute('data-tone')).toBe('neutral');
    expect(element.textContent?.trim()).toBe('État lisible');
    const glyph = element.querySelector('svg') as SVGElement;
    expect(glyph.getAttribute('aria-hidden')).toBe('true');
    expect(glyph.getAttribute('stroke-width')).toBe('1.75');
  });

  it.each<StatusTone>(['neutral', 'info', 'success', 'warning', 'error'])(
    'always pairs the %s tone with a distinct decorative glyph',
    (tone) => {
      const element = renderStatus(tone);
      expect(element.getAttribute('data-tone')).toBe(tone);
      const glyph = element.querySelector('svg');
      expect(glyph).not.toBeNull();
      expect(glyph?.getAttribute('aria-hidden')).toBe('true');
      expect(glyph?.querySelectorAll('path, circle').length).toBeGreaterThan(0);
    },
  );

  it('keeps the caller announcement role on the host', () => {
    TestBed.configureTestingModule({ imports: [StatusHost] });
    const fixture = TestBed.createComponent(StatusHost);
    fixture.componentInstance.tone = 'error';
    fixture.detectChanges();
    const host = fixture.nativeElement.querySelector('app-status') as HTMLElement;
    expect(host.getAttribute('role')).toBe('status');
    expect(host.getAttribute('data-tone')).toBe('error');
  });
});

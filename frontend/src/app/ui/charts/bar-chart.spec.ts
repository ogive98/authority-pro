import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { initI18nTesting, provideI18nTesting } from '../../core/i18n/i18n.testing';
import { BarChartComponent } from './bar-chart';
import { ChartDatum } from './chart-model';

function render(data: ChartDatum[]) {
  TestBed.configureTestingModule({
    imports: [BarChartComponent],
    providers: provideI18nTesting(),
  });
  initI18nTesting('en');
  const fixture = TestBed.createComponent(BarChartComponent);
  fixture.componentRef.setInput('heading', 'Resources');
  fixture.componentRef.setInput('ariaLabel', 'Resources per module');
  fixture.componentRef.setInput('emptyLabel', 'No data to display.');
  fixture.componentRef.setInput('data', data);
  fixture.detectChanges();
  return fixture;
}

describe('BarChartComponent', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('renders one labelled bar per datum with a proportional width', () => {
    const fixture = render([
      { id: 'runtime', label: 'runtime', value: 4 },
      { id: 'identity', label: 'identity', value: 1 },
    ]);
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('figcaption')?.textContent?.trim()).toBe('Resources');
    const list = element.querySelector('.bars');
    expect(list?.getAttribute('aria-label')).toBe('Resources per module');
    const rows = Array.from(element.querySelectorAll('.bar'));
    expect(rows).toHaveLength(2);
    expect(rows[0].textContent).toContain('runtime');
    expect(rows[0].textContent).toContain('4');
    expect(rows[1].textContent).toContain('identity');
    expect(rows[1].textContent).toContain('1');
    const fills = Array.from(element.querySelectorAll('.bar-fill')) as HTMLElement[];
    expect(fills.map((fill) => fill.style.width)).toEqual(['100%', '25%']);
    expect(element.querySelector('.bar-track')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('formats values for the active locale', () => {
    const fixture = render([{ id: 'runtime', label: 'runtime', value: 1234 }]);
    expect(fixture.nativeElement.textContent).toContain('1,234');
  });

  it('keeps zero values at zero width', () => {
    const fixture = render([{ id: 'runtime', label: 'runtime', value: 0 }]);
    const fill = fixture.nativeElement.querySelector('.bar-fill') as HTMLElement;
    expect(fill.style.width).toBe('0%');
  });

  it('shows the empty label instead of an empty chart', () => {
    const fixture = render([]);
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('.bars')).toBeNull();
    expect(element.querySelector('.chart-empty')?.textContent?.trim()).toBe('No data to display.');
  });
});

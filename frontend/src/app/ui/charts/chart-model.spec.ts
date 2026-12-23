import { describe, expect, it } from 'vitest';
import {
  ChartDatum,
  DONUT_CIRCUMFERENCE,
  barLayout,
  donutLayout,
  formatCount,
  formatShare,
} from './chart-model';

const data: ChartDatum[] = [
  { id: 'runtime', label: 'runtime', value: 3 },
  { id: 'identity', label: 'identity', value: 1 },
];

describe('chart model', () => {
  it('lays out bars relative to the largest positive value', () => {
    const bars = barLayout([
      { id: 'a', label: 'a', value: 10 },
      { id: 'b', label: 'b', value: 5 },
      { id: 'c', label: 'c', value: -2 },
    ]);
    expect(bars.map((bar) => bar.percent)).toEqual([100, 50, 0]);
  });

  it('keeps bar widths at zero when no value is positive', () => {
    expect(barLayout([])).toEqual([]);
    expect(barLayout([{ id: 'a', label: 'a', value: 0 }]).map((bar) => bar.percent)).toEqual([0]);
  });

  it('returns no donut segment when nothing is positive', () => {
    expect(donutLayout([])).toEqual({ total: 0, segments: [] });
    expect(donutLayout([{ id: 'a', label: 'a', value: 0 }])).toEqual({ total: 0, segments: [] });
    expect(donutLayout([{ id: 'a', label: 'a', value: -4 }])).toEqual({ total: 0, segments: [] });
  });

  it('computes shares, offsets and series for donut segments', () => {
    const layout = donutLayout(data);
    expect(layout.total).toBe(4);
    expect(layout.segments).toHaveLength(2);
    const [first, second] = layout.segments;
    expect(first.share).toBeCloseTo(0.75);
    expect(first.series).toBe(1);
    expect(first.dashOffset).toBeCloseTo(0);
    expect(first.dashArray).toBe(`${0.75 * DONUT_CIRCUMFERENCE} ${0.25 * DONUT_CIRCUMFERENCE}`);
    expect(second.share).toBeCloseTo(0.25);
    expect(second.series).toBe(2);
    expect(second.dashOffset).toBeCloseTo(-0.75 * DONUT_CIRCUMFERENCE);
  });

  it('clamps negative values and cycles the series palette', () => {
    const layout = donutLayout([
      { id: 'negative', label: 'negative', value: -5 },
      { id: 'a', label: 'a', value: 3 },
      { id: 'b', label: 'b', value: 2 },
      { id: 'c', label: 'c', value: 1 },
      { id: 'd', label: 'd', value: 1 },
      { id: 'e', label: 'e', value: 1 },
      { id: 'f', label: 'f', value: 1 },
      { id: 'g', label: 'g', value: 1 },
    ]);
    expect(layout.total).toBe(10);
    expect(layout.segments[0].value).toBe(0);
    expect(layout.segments[0].share).toBe(0);
    expect(layout.segments[5].series).toBe(1);
    expect(layout.segments.map((segment) => segment.series)).toEqual([1, 2, 3, 4, 5, 1, 2, 3]);
  });

  it('treats non-finite values as zero', () => {
    const metrics = [
      { id: 'nan', label: 'nan', value: Number.NaN },
      { id: 'a', label: 'a', value: 4 },
      { id: 'inf', label: 'inf', value: Number.POSITIVE_INFINITY },
    ];
    const bars = barLayout(metrics);
    expect(bars.map((bar) => bar.value)).toEqual([0, 4, 0]);
    expect(bars.map((bar) => bar.percent)).toEqual([0, 100, 0]);
    expect(barLayout([{ id: 'nan', label: 'nan', value: Number.NaN }])[0].percent).toBe(0);

    const layout = donutLayout(metrics);
    expect(layout.total).toBe(4);
    expect(layout.segments.map((segment) => segment.value)).toEqual([0, 4, 0]);
    expect(layout.segments.every((segment) => !segment.dashArray.includes('NaN'))).toBe(true);
    expect(donutLayout([{ id: 'nan', label: 'nan', value: Number.NaN }])).toEqual({
      total: 0,
      segments: [],
    });
  });

  it('formats counts and shares for the active locale', () => {
    expect(formatCount(1234, 'en-GB')).toBe('1,234');
    expect(formatCount(0, 'fr-FR')).toBe('0');
    expect(formatShare(0.75, 'en-GB')).toBe('75%');
  });
});

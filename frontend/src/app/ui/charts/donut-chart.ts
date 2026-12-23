import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  ChartDatum,
  DONUT_RADIUS,
  DONUT_STROKE,
  donutLayout,
  formatCount,
  formatShare,
} from './chart-model';

@Component({
  selector: 'app-donut-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './donut-chart.html',
  styleUrl: './donut-chart.css',
})
export class DonutChartComponent {
  private readonly i18n = inject(I18nService);

  readonly heading = input.required<string>();
  readonly ariaLabel = input.required<string>();
  readonly emptyLabel = input.required<string>();
  readonly totalLabel = input.required<string>();
  readonly data = input<readonly ChartDatum[]>([]);
  readonly radius = DONUT_RADIUS;
  readonly stroke = DONUT_STROKE;

  readonly layout = computed(() => {
    const locale = this.i18n.locale();
    const donut = donutLayout(this.data());
    return {
      total: formatCount(donut.total, locale),
      segments: donut.segments.map((segment) => ({
        ...segment,
        displayValue: formatCount(segment.value, locale),
        displayShare: formatShare(segment.share, locale),
      })),
    };
  });
}

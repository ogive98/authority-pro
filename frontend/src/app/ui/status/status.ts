import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'error';

@Component({
  selector: 'app-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './status.html',
  styleUrl: './status.css',
  host: {
    '[attr.data-tone]': 'tone()',
  },
})
export class StatusComponent {
  readonly tone = input<StatusTone>('neutral');
}

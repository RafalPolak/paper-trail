import { Component, input, output, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';

/** For actions that can't be undone: explains them first, and takes a second click. */
@Component({
  selector: 'pt-confirm-action',
  imports: [MatButton],
  template: `
    @if (asking()) {
      <ng-content />
      <div class="actions">
        <button matButton="filled" type="button" [disabled]="busy()" (click)="confirmed.emit()">
          {{ confirmLabel() }}
        </button>
        <button matButton="outlined" type="button" [disabled]="busy()" (click)="asking.set(false)">
          Keep it
        </button>
      </div>
    } @else {
      <button matButton="outlined" type="button" (click)="asking.set(true)">{{ label() }}</button>
    }
  `,
  styles: `
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem 1.25rem;
    }
  `,
})
export class ConfirmAction {
  readonly label = input.required<string>();
  readonly confirmLabel = input.required<string>();
  readonly busy = input(false);
  readonly confirmed = output();

  protected readonly asking = signal(false);
}

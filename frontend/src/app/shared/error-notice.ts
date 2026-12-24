import { Component, computed, input, output } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { problemMessage } from './problem';

/** Tells the user that something failed and offers the way out. */
@Component({
  selector: 'pt-error-notice',
  imports: [MatButton],
  template: `
    <div role="alert">
      <p>{{ message() }}</p>
      @if (retryLabel(); as label) {
        <button matButton="outlined" type="button" (click)="retry.emit()">{{ label }}</button>
      }
    </div>
  `,
  styles: `
    div {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.75rem 1rem;
      padding: 0.75rem 1rem;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }

    p {
      flex: 1 1 20rem;
      margin: 0;
      max-width: 65ch;
    }

    button {
      --mat-button-outlined-label-text-color: var(--mat-sys-on-error-container);
      --mat-button-outlined-outline-color: var(--mat-sys-on-error-container);
    }
  `,
})
export class ErrorNotice {
  readonly error = input.required<unknown>();
  /** Leave it out if trying again makes no sense. */
  readonly retryLabel = input<string>();
  readonly retry = output();

  protected readonly message = computed(() => problemMessage(this.error()));
}

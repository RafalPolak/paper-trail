import { Component, computed, DestroyRef, inject, input, signal } from '@angular/core';
import { formatDateTime, formatDistance } from './dates';

const REFRESH = 30_000;

/** Shows how much time is left, and keeps counting while the page is open. */
@Component({
  selector: 'pt-deadline',
  template: `<time [attr.datetime]="at()" [title]="exact()" [class.overdue]="overdue()">{{
    text()
  }}</time>`,
  styles: `
    time {
      white-space: nowrap;
    }

    .overdue {
      color: var(--mat-sys-error);
      font-weight: 600;
    }
  `,
})
export class Deadline {
  readonly at = input.required<string>();

  private readonly now = signal(Date.now());
  private readonly moment = computed(() => Date.parse(this.at()));

  protected readonly exact = computed(() => formatDateTime(this.at()));
  protected readonly overdue = computed(() => this.moment() < this.now());
  protected readonly text = computed(() => {
    const distance = formatDistance(this.moment(), this.now());
    return this.overdue() ? `Overdue, due ${distance}` : `Due ${distance}`;
  });

  constructor() {
    const timer = setInterval(() => this.now.set(Date.now()), REFRESH);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}

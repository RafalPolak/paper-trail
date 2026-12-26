import { Component, computed, input, linkedSignal } from '@angular/core';
import { MatButtonToggle, MatButtonToggleGroup } from '@angular/material/button-toggle';
import { ProcessView } from '../../api/models';
import { ProcessMap } from './process-map';

/** The diagrams of all processes behind a case, one at a time. */
@Component({
  selector: 'pt-process-maps',
  imports: [MatButtonToggle, MatButtonToggleGroup, ProcessMap],
  template: `
    @if (views().length > 1) {
      <mat-button-toggle-group
        aria-label="Which process"
        hideSingleSelectionIndicator
        [value]="shown()"
        (change)="shown.set($event.value)"
      >
        @for (process of views(); track process.name) {
          <mat-button-toggle [value]="process.name">{{ process.name }}</mat-button-toggle>
        }
      </mat-button-toggle-group>
    }
    @if (view(); as view) {
      <pt-process-map [view]="view" />
    }
  `,
  styles: `
    mat-button-toggle-group {
      max-width: 100%;
      margin-bottom: 0.75rem;
      overflow-x: auto;
    }
  `,
})
export class ProcessMaps {
  readonly views = input.required<ProcessView[]>();

  /** Starts with the process where something happens right now, which is the last one that is not over. */
  protected readonly shown = linkedSignal(() => {
    const views = this.views();
    return (views.filter((view) => !view.over).at(-1) ?? views[0])?.name;
  });
  protected readonly view = computed(() => this.views().find((view) => view.name === this.shown()));
}

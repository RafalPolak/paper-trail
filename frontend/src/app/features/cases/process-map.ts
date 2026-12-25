import {
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  InjectionToken,
  input,
  signal,
  viewChild,
  ViewEncapsulation,
} from '@angular/core';
import { MatButton } from '@angular/material/button';
import { ProcessView } from '../../api/models';

/** The parts of bpmn-js that we use. */
export interface DiagramViewer {
  importXML(xml: string): Promise<unknown>;
  get(service: 'canvas'): DiagramCanvas;
  get(service: 'elementRegistry'): { get(id: string): DiagramElement | undefined };
  get(service: 'zoomScroll'): { toggle(on: boolean): void; stepZoom(steps: number): void };
  destroy(): void;
}

interface DiagramCanvas {
  addMarker(id: string, marker: string): void;
  zoom(level: 'fit-viewport', center: 'auto'): void;
}

interface DiagramElement {
  businessObject: { $type: string; name?: string };
}

type DiagramViewerClass = new (options: object) => DiagramViewer;

/** Loads bpmn-js only when somebody looks at a diagram. Tests replace it, because it needs a real browser. */
export const DIAGRAM_VIEWER = new InjectionToken<() => Promise<DiagramViewerClass>>(
  'DIAGRAM_VIEWER',
  {
    factory: () => () =>
      import('bpmn-js/lib/NavigatedViewer').then((m) => m.default as unknown as DiagramViewerClass),
  },
);

/** Shapes follow the theme, so the diagram also works in the dark. */
const COLORS = {
  defaultFillColor: 'var(--mat-sys-surface)',
  defaultStrokeColor: 'var(--mat-sys-on-surface)',
  defaultLabelColor: 'var(--mat-sys-on-surface)',
};

/** The diagram of a process, with the steps that are done, running or stuck. */
@Component({
  selector: 'pt-process-map',
  imports: [MatButton],
  templateUrl: './process-map.html',
  // The bpmn.io mark in the corner belongs to the license of bpmn-js. Don't hide it.
  styleUrl: './process-map.scss',
  encapsulation: ViewEncapsulation.None,
  host: { class: 'pt-process-map' },
})
export class ProcessMap {
  readonly view = input.required<ProcessView>();

  private readonly loadViewer = inject(DIAGRAM_VIEWER);
  private readonly canvas = viewChild.required<ElementRef<HTMLElement>>('canvas');
  private readonly viewer = signal<DiagramViewer | undefined>(undefined);

  protected readonly failed = signal(false);
  private readonly names = signal<ReadonlyMap<string, string>>(new Map());

  /** The same information as the colors, for everyone who can't see them. */
  protected readonly running = computed(() => this.namesOf(this.view().activeSteps));
  protected readonly stuck = computed(() => this.namesOf(this.view().failedSteps));

  constructor() {
    effect(() => void this.draw(this.view()));
    inject(DestroyRef).onDestroy(() => this.viewer()?.destroy());
  }

  protected zoom(steps: number): void {
    this.viewer()?.get('zoomScroll').stepZoom(steps);
  }

  protected fit(): void {
    this.viewer()?.get('canvas').zoom('fit-viewport', 'auto');
  }

  private async draw(view: ProcessView): Promise<void> {
    try {
      const Viewer = await this.loadViewer();
      const viewer = new Viewer({
        container: this.canvas().nativeElement,
        bpmnRenderer: COLORS,
      });
      this.viewer()?.destroy();
      this.viewer.set(viewer);
      await viewer.importXML(view.diagram);
      // Scrolling the page must not zoom the diagram. There are buttons for that.
      viewer.get('zoomScroll').toggle(false);
      this.mark(viewer, view);
      this.fit();
    } catch {
      this.failed.set(true);
    }
  }

  private mark(viewer: DiagramViewer, view: ProcessView): void {
    const canvas = viewer.get('canvas');
    const registry = viewer.get('elementRegistry');
    const names = new Map<string, string>();
    const markers: [string[], string][] = [
      [view.completedSteps, 'pt-done'],
      [view.activeSteps, 'pt-running'],
      [view.failedSteps, 'pt-stuck'],
    ];
    for (const [steps, marker] of markers) {
      for (const id of steps) {
        const element = registry.get(id)?.businessObject;
        if (!element) {
          continue;
        }
        canvas.addMarker(id, marker);
        // A subprocess only contains the steps that people care about.
        if (element.name && element.$type !== 'bpmn:SubProcess') {
          names.set(id, element.name);
        }
      }
    }
    this.names.set(names);
  }

  private namesOf(steps: string[]): string {
    return steps.flatMap((id) => this.names().get(id) ?? []).join(', ');
  }
}

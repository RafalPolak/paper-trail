import { DOCUMENT } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { Api } from '../api/api';
import { downloadDocument } from '../api/functions';
import { PermitDocumentType, StoredDocument } from '../api/models';
import { formatDateTime } from './dates';
import { formatSize } from './file-size';
import { problemMessage } from './problem';

/** An uploaded document. Clicking it downloads the file. */
@Component({
  selector: 'pt-stored-file',
  imports: [MatButton],
  template: `
    <button matButton type="button" [disabled]="busy()" (click)="download()">
      {{ document().filename }}
    </button>
    <span class="facts">{{ facts() }}</span>
    @if (error(); as error) {
      <span class="error" role="alert">{{ error }}</span>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: 0 0.5rem;
    }

    button {
      --mat-button-text-horizontal-padding: 0;
      min-width: 0;
      text-decoration: underline;
      overflow-wrap: anywhere;
    }

    .facts {
      color: var(--pt-muted);
      font: var(--mat-sys-body-medium);
    }

    .error {
      flex-basis: 100%;
      color: var(--mat-sys-error);
    }
  `,
})
export class StoredFile {
  readonly applicationId = input.required<string>();
  readonly type = input.required<PermitDocumentType>();
  readonly document = input.required<StoredDocument>();

  private readonly api = inject(Api);
  private readonly page = inject(DOCUMENT);

  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly facts = computed(() => {
    const { size, uploadedAt } = this.document();
    return `${formatSize(size)}, sent ${formatDateTime(uploadedAt)}`;
  });

  /** A plain link can't carry the access token, so this fetches the file first. */
  protected async download(): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      const file = await this.api.invoke(downloadDocument, {
        applicationId: this.applicationId(),
        documentType: this.type(),
      });
      const link = this.page.createElement('a');
      link.href = URL.createObjectURL(file);
      link.download = this.document().filename;
      link.click();
      URL.revokeObjectURL(link.href);
    } catch (error) {
      this.error.set(problemMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}

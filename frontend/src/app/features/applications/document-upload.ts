import { Component, computed, inject, input, output, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { Api } from '../../api/api';
import { uploadDocument } from '../../api/functions';
import { DocumentSlot } from '../../api/models';
import { PERMIT_DOCUMENT_LABELS } from '../../shared/permit-labels';
import { problemMessage } from '../../shared/problem';
import { StoredFile } from '../../shared/stored-file';

const LIMIT = 10 * 1024 * 1024;

/** One required document: what is there, and a button to add or replace it. */
@Component({
  selector: 'pt-document-upload',
  imports: [MatButton, StoredFile],
  template: `
    <div>
      <h3>{{ label() }}</h3>
      @if (slot().document; as document) {
        <pt-stored-file
          [applicationId]="applicationId()"
          [type]="slot().type"
          [document]="document"
        />
      }
      @if (slot().needed && slot().uploadable) {
        <p class="needed">
          {{ slot().document ? 'Please send a new version' : 'Not uploaded yet' }}
        </p>
      } @else if (!slot().document) {
        <p class="needed">Not uploaded</p>
      }
      @if (error(); as error) {
        <p class="error" role="alert">{{ error }}</p>
      }
    </div>
    @if (slot().uploadable) {
      <button
        matButton="outlined"
        type="button"
        [disabled]="busy()"
        [attr.aria-label]="action() + ' ' + label().toLowerCase()"
        (click)="picker.click()"
      >
        {{ busy() ? 'Uploading' : action() }}
      </button>
      <input
        #picker
        type="file"
        hidden
        accept=".pdf,.jpg,.jpeg,.png"
        [attr.aria-label]="label()"
        (change)="upload(picker)"
      />
    }
  `,
  styleUrl: './document-upload.scss',
})
export class DocumentUpload {
  readonly applicationId = input.required<string>();
  readonly slot = input.required<DocumentSlot>();
  readonly uploaded = output();

  private readonly api = inject(Api);

  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly label = computed(() => PERMIT_DOCUMENT_LABELS[this.slot().type]);
  protected readonly action = computed(() => (this.slot().needed ? 'Upload' : 'Replace'));

  protected async upload(picker: HTMLInputElement): Promise<void> {
    const file = picker.files?.[0];
    // Without this, choosing the same file again would do nothing.
    picker.value = '';
    if (!file) {
      return;
    }
    if (file.size > LIMIT) {
      this.error.set('This file is larger than 10 MB. Please make it smaller first.');
      return;
    }
    this.busy.set(true);
    this.error.set('');
    try {
      await this.api.invoke(uploadDocument, {
        applicationId: this.applicationId(),
        documentType: this.slot().type,
        body: { file },
      });
      this.uploaded.emit();
    } catch (error) {
      this.error.set(problemMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}

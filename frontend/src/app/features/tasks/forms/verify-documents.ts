import { Component, computed, effect, inject, linkedSignal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { PermitDocumentType } from '../../../api/models';
import { PERMIT_DOCUMENT_LABELS } from '../../../shared/permit-labels';
import { ProjectFacts } from '../../../shared/project-facts';
import { StoredFile } from '../../../shared/stored-file';
import { TaskWork } from '../task-work';

const LIMIT = 1000;

@Component({
  selector: 'pt-verify-documents',
  imports: [
    MatButton,
    MatCheckbox,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    ProjectFacts,
    ReactiveFormsModule,
    StoredFile,
  ],
  templateUrl: './verify-documents.html',
  styleUrl: './verify-documents.scss',
})
export class VerifyDocuments {
  protected readonly work = inject(TaskWork);
  protected readonly check = this.work.contextOf('pt:verify-documents');

  /** Documents to send again. Starts with those that were never sent. */
  protected readonly problems = linkedSignal<ReadonlySet<PermitDocumentType>>(
    () =>
      new Set(
        this.check()
          ?.slots.filter((slot) => slot.needed)
          .map((slot) => slot.type),
      ),
  );
  protected readonly locked = computed(() => !this.work.mine() || this.work.busy());

  protected readonly form = inject(NonNullableFormBuilder).group({
    note: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly labels = PERMIT_DOCUMENT_LABELS;

  constructor() {
    effect(() => {
      if (this.locked()) {
        this.form.disable();
      } else {
        this.form.enable();
      }
    });
  }

  protected mark(type: PermitDocumentType, isProblem: boolean): void {
    this.problems.update((problems) => {
      const changed = new Set(problems);
      if (isProblem) {
        changed.add(type);
      } else {
        changed.delete(type);
      }
      return changed;
    });
  }

  protected save(tryLeft: boolean): void {
    const problems = [...this.problems()];
    if (problems.length === 0) {
      void this.work.complete(
        { formKey: 'pt:verify-documents', problems },
        'Documents accepted. The review can start.',
      );
    } else if (this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:verify-documents', problems, note: this.form.getRawValue().note.trim() },
        tryLeft
          ? 'Saved. We are asking the applicant for the documents.'
          : 'Application rejected. We are telling the applicant.',
      );
    }
  }
}

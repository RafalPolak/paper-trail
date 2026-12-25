import { computed, effect, inject, Injectable, resource, Signal, signal } from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { Api } from '../../api/api';
import { claimTask, completeTask, getTask, releaseTask } from '../../api/functions';
import { TaskContext, TaskSubmission } from '../../api/models';

type ContextOf<K> = Extract<TaskContext, { formKey: K }>;

/**
 * The task on the user's desk. The task page provides it, and the form inside the page uses it to
 * read the case and to finish the task.
 */
@Injectable()
export class TaskWork {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);

  readonly taskId = signal<string | undefined>(undefined);
  readonly details = resource({
    params: () => this.taskId(),
    loader: ({ params }) => this.api.invoke(getTask, { taskId: params }),
  });

  readonly busy = signal(false);
  readonly error = signal<unknown>(undefined);

  readonly mine = computed(() => this.details.value()?.task.claim === 'MINE');

  /** What the form with this key works on. Empty while it loads. */
  contextOf<K extends TaskContext['formKey']>(formKey: K): Signal<ContextOf<K> | undefined> {
    return computed(() => {
      const context = this.details.value()?.context;
      return context?.formKey === formKey ? (context as ContextOf<K>) : undefined;
    });
  }

  /** Lets people change a form only while the task is theirs. Call it in the form's constructor. */
  lockUntilClaimed(form: AbstractControl): void {
    effect(() => {
      if (this.mine() && !this.busy()) {
        form.enable();
      } else {
        form.disable();
      }
    });
  }

  claim(taskId: string): Promise<void> {
    return this.run(async () => {
      await this.api.invoke(claimTask, { taskId });
      this.details.reload();
    });
  }

  release(taskId: string): Promise<void> {
    return this.run(async () => {
      await this.api.invoke(releaseTask, { taskId });
      await this.router.navigateByUrl('/inbox?tab=group');
    });
  }

  /** @param confirmation tells the user what they achieved, in the past tense */
  complete(submission: TaskSubmission, confirmation: string): Promise<void> {
    return this.run(async () => {
      const taskId = this.taskId() as string;
      await this.api.invoke(completeTask, { taskId, body: submission });
      this.snackBar.open(confirmation, undefined, { duration: 5000 });
      await this.router.navigateByUrl('/inbox');
    });
  }

  private async run(action: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await action();
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}

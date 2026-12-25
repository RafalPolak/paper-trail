import { AbstractControl, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

/** Makes a text mandatory while another question has this answer. Call it in the form's constructor. */
export function requireWhile(text: AbstractControl, question: AbstractControl, answer: unknown) {
  question.valueChanges.pipe(takeUntilDestroyed()).subscribe((chosen) => {
    if (chosen === answer) {
      text.addValidators(Validators.required);
    } else {
      text.removeValidators(Validators.required);
    }
    text.updateValueAndValidity();
  });
}

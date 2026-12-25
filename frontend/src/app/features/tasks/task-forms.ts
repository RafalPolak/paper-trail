import { Type } from '@angular/core';
import { TaskSubmission } from '../../api/models';

/**
 * The form for every kind of task. A missing entry doesn't compile: the keys come from the API
 * contract, and a backend test keeps the contract in step with the BPMN models.
 */
export const TASK_FORMS: Record<TaskSubmission['formKey'], () => Promise<Type<unknown>>> = {
  'pt:answer-enquiry': () => import('./forms/answer-enquiry').then((m) => m.AnswerEnquiry),
  'pt:verify-identity': () => import('./forms/verify-identity').then((m) => m.VerifyIdentity),
  'pt:verify-documents': () => import('./forms/verify-documents').then((m) => m.VerifyDocuments),
  'pt:schedule-inspection': () =>
    import('./forms/schedule-inspection').then((m) => m.ScheduleInspection),
  'pt:reassign-inspection': () =>
    import('./forms/reassign-inspection').then((m) => m.ReassignInspection),
  'pt:record-inspection': () => import('./forms/record-inspection').then((m) => m.RecordInspection),
  'pt:structural-review': () => import('./forms/structural-review').then((m) => m.StructuralReview),
};

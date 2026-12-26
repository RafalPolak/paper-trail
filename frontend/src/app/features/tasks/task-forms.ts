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
  'pt:departmental-review': () =>
    import('./forms/departmental-review').then((m) => m.DepartmentalReview),
  'pt:decide-application': () =>
    import('./forms/decide-application').then((m) => m.DecideApplication),
  'pt:supervisor-signoff': () =>
    import('./forms/supervisor-signoff').then((m) => m.SupervisorSignoff),
  'pt:review-overdue-case': () =>
    import('./forms/review-overdue-case').then((m) => m.ReviewOverdueCase),
  'pt:assess-moratorium': () => import('./forms/assess-moratorium').then((m) => m.AssessMoratorium),
  'pt:appeal-admissibility': () =>
    import('./forms/appeal-admissibility').then((m) => m.AppealAdmissibility),
  'pt:panel-vote': () => import('./forms/panel-vote').then((m) => m.PanelVote),
  'pt:chair-decision': () => import('./forms/chair-decision').then((m) => m.ChairDecision),
  'pt:contact-holder': () => import('./forms/contact-holder').then((m) => m.ContactHolder),
};

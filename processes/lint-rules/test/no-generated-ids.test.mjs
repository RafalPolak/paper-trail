import assert from 'node:assert/strict';
import { test } from 'node:test';
import noGeneratedIds from '../rules/no-generated-ids.js';

function reportsFor(id) {
  const reported = [];
  noGeneratedIds().check({ id }, { report: (element) => reported.push(element) });
  return reported;
}

for (const id of ['Activity_0x1y2z3', 'Gateway_1abc234', 'Event_0k3j2h1', 'Flow_12ab3cd', 'Process_0abcdef']) {
  test(`rejects ${id}`, () => assert.deepEqual(reportsFor(id), [id]));
}

for (const id of ['Task_VerifyDocuments', 'Event_Started', 'Event_started', 'Flow_Complete_Yes', 'pt-enquiry', undefined]) {
  test(`accepts ${id}`, () => assert.deepEqual(reportsFor(id), []));
}

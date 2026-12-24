// Lints every BPMN file in the repository: the real processes and the small models used by tests.
import { spawnSync } from 'node:child_process';
import { globSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';

const files = globSync(['bpmn/**/*.bpmn', '../backend/src/test/resources/**/*.bpmn']);

if (files.length === 0) {
  console.error('No BPMN files found. Is the script running in the processes folder?');
  process.exit(1);
}

const manifest = createRequire(import.meta.url).resolve('bpmnlint/package.json');
const { status } = spawnSync(
  process.execPath,
  [join(dirname(manifest), 'bin', 'bpmnlint.js'), '--max-warnings=0', ...files],
  { stdio: 'inherit' }
);

if (status === 0) {
  console.log(`${files.length} models passed.`);
}
process.exit(status ?? 1);

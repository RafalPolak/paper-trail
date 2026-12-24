// Rewrites BPMN files with a generated diagram layout, using the libraries behind Camunda Modeler.
// Usage: npm run layout -- path/to/model.bpmn
// Only use it on models written by hand. It replaces any layout made in the Modeler.
import { readFile, writeFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { layoutProcess } from 'bpmn-auto-layout';
import { BpmnModdle } from 'bpmn-moddle';

const require = createRequire(import.meta.url);
const moddle = new BpmnModdle({
  camunda: require('camunda-bpmn-moddle/resources/camunda.json'),
  modeler: require('modeler-moddle/resources/modeler.json')
});

for (const file of process.argv.slice(2)) {
  const { rootElement, warnings } = await moddle.fromXML(await layoutProcess(await readFile(file, 'utf8')));
  if (warnings.length > 0) {
    throw new Error(`${file}: ${warnings.map((warning) => warning.message).join('; ')}`);
  }
  tidy(rootElement);
  const { xml } = await moddle.toXML(rootElement, { format: true });
  await writeFile(file, xml);
  console.log(`Laid out ${file}`);
}

/** Repairs two gaps in the generated layout: stacked boundary events and missing associations. */
function tidy(definitions) {
  const plane = definitions.diagrams[0].plane;
  const di = new Map(plane.planeElement.map((element) => [element.bpmnElement, element]));
  const elements = [...di.keys()];

  const byHost = Map.groupBy(elements.filter((element) => element.attachedToRef), (event) => event.attachedToRef);
  for (const [host, events] of byHost) {
    const { x, y, width, height } = di.get(host).bounds;
    events.forEach((event, index) => {
      const { bounds, label } = di.get(event);
      const position = events.length === 1 ? 0.5 : index / (events.length - 1);
      const left = Math.round(x + width * position - bounds.width / 2);
      const top = y + height - bounds.height / 2;
      const [dx, dy] = [left - bounds.x, top - bounds.y];
      Object.assign(bounds, { x: left, y: top });
      if (label?.bounds) {
        Object.assign(label.bounds, { x: label.bounds.x + dx, y: label.bounds.y + dy });
      }
      for (const flow of event.outgoing ?? []) {
        const [start, next] = di.get(flow).waypoint;
        const vertical = next.x === start.x;
        Object.assign(start, { x: start.x + dx, y: start.y + dy });
        if (vertical) {
          next.x = start.x;
        }
      }
    });
  }

  const processes = definitions.rootElements.filter((element) => element.$type === 'bpmn:Process');
  for (const association of processes.flatMap((process) => process.artifacts ?? [])) {
    if (association.$type !== 'bpmn:Association' || di.has(association)) {
      continue;
    }
    const waypoint = [association.sourceRef, association.targetRef].map((end) => {
      const { x, y, width, height } = di.get(end).bounds;
      return moddle.create('dc:Point', { x: x + width / 2, y: y + height / 2 });
    });
    const edge = moddle.create('bpmndi:BPMNEdge', {
      id: `${association.id}_di`,
      bpmnElement: association,
      waypoint
    });
    edge.$parent = plane;
    plane.planeElement.push(edge);
  }
}

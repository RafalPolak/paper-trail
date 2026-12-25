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

/** Repairs gaps in the generated layout. */
function tidy(definitions) {
  spreadBoundaryEvents(definitions);
  placeLabels(definitions);
  drawAssociations(definitions);
  separateSubprocesses(definitions);
}

/** Without this, all boundary events of a task lie on top of each other. */
function spreadBoundaryEvents(definitions) {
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
}

/** Compensation handlers are connected by associations, which the generator leaves out. */
function drawAssociations(definitions) {
  const plane = definitions.diagrams[0].plane;
  const di = new Map(plane.planeElement.map((element) => [element.bpmnElement, element]));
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

/** Without a stored place, viewers guess one, break words in the middle, and write across lines. */
function placeLabels(definitions) {
  for (const { plane } of definitions.diagrams) {
    for (const element of plane.planeElement) {
      const { bpmnElement, bounds: shape, waypoint } = element;
      const bounds = bpmnElement.name && (waypoint ? flowLabel(bpmnElement, waypoint) : shapeLabel(bpmnElement, shape));
      if (bounds) {
        element.label = moddle.create('bpmndi:BPMNLabel', { bounds: moddle.create('dc:Bounds', bounds) });
      }
    }
  }
}

function shapeLabel(element, { x, y, width, height }) {
  const center = x + width / 2;
  if (element.$instanceOf('bpmn:Gateway')) {
    return { x: center - 45, y: y - 30, width: 90, height: 28 };
  }
  if (element.$instanceOf('bpmn:BoundaryEvent')) {
    // Next to the line that leaves the event at the bottom.
    return { x: x + width, y: y + height / 2 + 4, width: 62, height: 28 };
  }
  if (element.$instanceOf('bpmn:Event')) {
    return { x: center - 45, y: y + height + 4, width: 90, height: 28 };
  }
  return undefined;
}

/** Above the start of the last horizontal part, where flows from the same gateway have already separated. */
function flowLabel({ name }, waypoint) {
  const needed = name.length * 6 + 12;
  const width = Math.min(90, needed);
  const height = needed > 90 ? 28 : 14;
  for (let end = waypoint.length - 1; end > 0; end--) {
    const [from, to] = [waypoint[end - 1], waypoint[end]];
    if (from.y === to.y && to.x - from.x >= 40) {
      return { x: from.x + 6, y: from.y - height - 4, width, height };
    }
  }
  return undefined;
}

/** Every collapsed subprocess gets a diagram of its own, which viewers open on demand. */
function separateSubprocesses(definitions) {
  const [{ plane: main }] = definitions.diagrams;
  const subprocesses = main.planeElement
    .filter(({ bpmnElement, isExpanded }) => bpmnElement.$instanceOf('bpmn:SubProcess') && !isExpanded)
    .map(({ bpmnElement }) => bpmnElement);
  for (const subprocess of subprocesses) {
    const inside = main.planeElement.filter(({ bpmnElement }) => bpmnElement.$parent === subprocess);
    main.planeElement = main.planeElement.filter((element) => !inside.includes(element));
    const plane = moddle.create('bpmndi:BPMNPlane', {
      id: `${subprocess.id}_plane`,
      bpmnElement: subprocess,
      planeElement: inside
    });
    definitions.diagrams.push(moddle.create('bpmndi:BPMNDiagram', { id: `${subprocess.id}_diagram`, plane }));
  }
}

/**
 * Rejects IDs that Camunda Modeler generates, such as Activity_0x1y2z3. IDs show up in tests,
 * code, logs and the database, so they have to say what the element is.
 */
const GENERATED = /^(Activity|Gateway|Event|Flow|Process|Message|Signal|Error|Escalation)_[0-9a-z]{7}$/;

// "Event_Started" has seven characters after the prefix too. Generated ones always contain a digit.
const looksGenerated = (id) => GENERATED.test(id) && /_.*\d/.test(id);

module.exports = function() {
  return {
    check(node, reporter) {
      if (node.id && looksGenerated(node.id)) {
        reporter.report(node.id, `Replace the generated ID "${node.id}" with a meaningful one`);
      }
    }
  };
};

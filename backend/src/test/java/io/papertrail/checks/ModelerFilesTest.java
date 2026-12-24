package io.papertrail.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.operaton.bpm.model.bpmn.Bpmn;
import org.operaton.bpm.model.bpmn.instance.Process;
import org.operaton.bpm.model.bpmn.instance.ServiceTask;
import org.operaton.bpm.model.bpmn.instance.UserTask;

/**
 * Phase 0 check 2: code can read files in the {@code camunda:} namespace, which is what Camunda Modeler
 * writes. The other checks prove that the engine runs them.
 */
class ModelerFilesTest {

    @Test
    void camundaAttributesAreReadable() {
        var model = Bpmn.readModelFromStream(getClass().getResourceAsStream("/checks/transaction-check.bpmn"));
        UserTask confirm = model.getModelElementById("Task_Confirm");
        ServiceTask send = model.getModelElementById("Task_Send");
        Process process = model.getModelElementById("check-transaction");

        assertThat(confirm.getOperatonFormKey()).isEqualTo("pt:confirm");
        assertThat(confirm.getOperatonCandidateGroupsList()).containsExactly("clerks");
        assertThat(send.getOperatonDelegateExpression()).isEqualTo("${sendMessage}");
        assertThat(send.isOperatonAsyncBefore()).isTrue();
        assertThat(process.getOperatonHistoryTimeToLiveString()).isEqualTo("P1D");
    }
}

package io.papertrail.workflow.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.operaton.bpm.engine.history.IncidentState;
import org.operaton.bpm.engine.impl.history.event.HistoricIncidentEventEntity;
import org.operaton.bpm.engine.runtime.Incident;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** One alarm for each stuck step, however many reports the engine sends about it. */
@ExtendWith(OutputCaptureExtension.class)
class IncidentAlarmTest {

    private final BusinessKeys businessKeys = mock();
    private final IncidentAlarm alarm = new IncidentAlarm(businessKeys);

    @Test
    void aStuckStepIsAnErrorWithTheIdOfTheCase(CapturedOutput output) {
        when(businessKeys.of(Set.of("instance-1"))).thenReturn(Map.of("instance-1", "case-1"));

        alarm.on(incident("instance-1", "1", "1", IncidentState.DEFAULT));

        assertThat(output).contains("ERROR", "Step Task_SendAnswer of pt-enquiry is stuck. Case case-1");
    }

    @Test
    void theSameProblemIsNotReportedAgain(CapturedOutput output) {
        alarm.on(incident("caller", "2", "1", IncidentState.DEFAULT));
        alarm.on(incident("instance-1", "1", "1", IncidentState.RESOLVED));

        assertThat(output).doesNotContain("is stuck");
    }

    /** An exception in here would keep the engine from writing the incident down. */
    @Test
    void aTimerThatCouldNotStartItsProcessHasNoCase(CapturedOutput output) {
        when(businessKeys.of(any())).thenReturn(Map.of());

        alarm.on(incident(null, "1", "1", IncidentState.DEFAULT));

        assertThat(output).contains("Case unknown, process instance null");
    }

    private static HistoricIncidentEventEntity incident(
            String processInstanceId, String id, String rootCause, IncidentState state) {
        var incident = new HistoricIncidentEventEntity();
        incident.setId(id);
        incident.setRootCauseIncidentId(rootCause);
        incident.setIncidentType(Incident.FAILED_JOB_HANDLER_TYPE);
        incident.setActivityId("Task_SendAnswer");
        incident.setProcessDefinitionKey("pt-enquiry");
        incident.setProcessInstanceId(processInstanceId);
        incident.setIncidentState(state.getStateCode());
        return incident;
    }
}

package io.papertrail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import io.papertrail.api.generated.model.TaskContext;
import io.papertrail.api.generated.model.TaskSubmission;
import io.papertrail.permit.ApplicationStatus;
import io.papertrail.support.IntegrationTest;
import io.papertrail.tasks.internal.TaskActions;
import io.papertrail.workflow.ExternalSideEffect;
import io.papertrail.workflow.ProcessMessage;
import io.papertrail.workflow.ProcessSignal;
import io.papertrail.workflow.internal.Sla;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.delegate.JavaDelegate;
import org.operaton.bpm.model.bpmn.Bpmn;
import org.operaton.bpm.model.bpmn.BpmnModelInstance;
import org.operaton.bpm.model.bpmn.instance.BoundaryEvent;
import org.operaton.bpm.model.bpmn.instance.BusinessRuleTask;
import org.operaton.bpm.model.bpmn.instance.CallActivity;
import org.operaton.bpm.model.bpmn.instance.CompensateEventDefinition;
import org.operaton.bpm.model.bpmn.instance.EndEvent;
import org.operaton.bpm.model.bpmn.instance.ErrorEventDefinition;
import org.operaton.bpm.model.bpmn.instance.EscalationEventDefinition;
import org.operaton.bpm.model.bpmn.instance.Event;
import org.operaton.bpm.model.bpmn.instance.Message;
import org.operaton.bpm.model.bpmn.instance.Process;
import org.operaton.bpm.model.bpmn.instance.ServiceTask;
import org.operaton.bpm.model.bpmn.instance.Signal;
import org.operaton.bpm.model.bpmn.instance.ThrowEvent;
import org.operaton.bpm.model.bpmn.instance.UserTask;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonIn;
import org.operaton.bpm.model.dmn.Dmn;
import org.operaton.bpm.model.dmn.instance.Decision;
import org.operaton.bpm.model.dmn.instance.InformationRequirement;
import org.operaton.bpm.model.xml.instance.ModelElementInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.web.util.HtmlUtils;

/** Diagrams and code are edited in different tools. These tests fail when they drift apart. */
@IntegrationTest
class ModelConsistencyIT {

    /** Finds {@code sla} in {@code ${sla.dueDate('x')}}. A name without a dot is a process variable or a delegate. */
    private static final Pattern BEAN_IN_EXPRESSION = Pattern.compile("[$#]\\{\\s*([a-zA-Z]\\w*)\\.");
    private static final Pattern DEADLINE = Pattern.compile("sla\\.\\w+\\('(\\w+)'\\)");

    private static final Pattern MILESTONE = Pattern.compile("milestones\\.reached\\(execution, '(\\w+)'\\)");

    @Autowired
    ApplicationContext context;

    @Autowired
    ResourcePatternResolver resources;

    @Autowired
    TaskActions taskActions;

    @Autowired
    Sla sla;

    private final List<BpmnModelInstance> models = new ArrayList<>();
    private final StringBuilder sources = new StringBuilder();

    @BeforeEach
    void readModels() throws IOException {
        for (var file : resources.getResources("classpath:bpmn/*.bpmn")) {
            // Quotes inside attributes are stored as &#39;
            sources.append(HtmlUtils.htmlUnescape(file.getContentAsString(StandardCharsets.UTF_8)));
            models.add(Bpmn.readModelFromStream(file.getInputStream()));
        }
        assertThat(models).isNotEmpty();
    }

    @Test
    void everyFormHasAHandlerAndAPlaceInTheApi() {
        var formKeys = all(UserTask.class).stream().map(UserTask::getOperatonFormKey).collect(Collectors.toSet());

        assertThat(formKeys).as("user tasks without a form key").doesNotContainNull();
        assertThat(taskActions.formKeys()).as("handlers").isEqualTo(formKeys);
        assertThat(formKeysInApi(TaskContext.class)).as("TaskContext in openapi.yaml").isEqualTo(formKeys);
        assertThat(formKeysInApi(TaskSubmission.class)).as("TaskSubmission in openapi.yaml").isEqualTo(formKeys);
    }

    @Test
    void everyDelegateExistsAndIsUsed() {
        var usedByModels = all(ServiceTask.class).stream()
                .map(ServiceTask::getOperatonDelegateExpression)
                .map(expression -> expression.replaceAll("[${}]", ""))
                .collect(Collectors.toSet());

        assertThat(context.getBeansOfType(JavaDelegate.class).keySet()).isEqualTo(usedByModels);
    }

    @Test
    void expressionsOnlyCallExistingBeans() {
        var names = find(BEAN_IN_EXPRESSION);

        names.removeAll(Set.of("execution", "decisionResult")); // Provided by the engine itself
        assertThat(names).isNotEmpty().allSatisfy(name -> assertThat(context.containsBean(name)).as(name).isTrue());
    }

    @Test
    void everyDeadlineIsConfigured() {
        assertThat(find(DEADLINE)).isNotEmpty().allSatisfy(
                name -> assertThatCode(() -> sla.duration(name)).doesNotThrowAnyException());
    }

    @Test
    void messagesInModelsAndCodeAreTheSame() {
        var inModels = all(Message.class).stream().map(Message::getName).collect(Collectors.toSet());
        var inCode = Arrays.stream(ProcessMessage.values())
                .map(ProcessMessage::nameInModel)
                .collect(Collectors.toSet());

        assertThat(inModels).isEqualTo(inCode);
    }

    @Test
    void signalsInModelsAndCodeAreTheSame() {
        var inModels = all(Signal.class).stream().map(Signal::getName).collect(Collectors.toSet());
        var inCode = Arrays.stream(ProcessSignal.values())
                .map(ProcessSignal::nameInModel)
                .collect(Collectors.toSet());

        assertThat(inModels).isEqualTo(inCode);
    }

    @Test
    void everyMilestoneIsAStatus() {
        assertThat(find(MILESTONE)).isNotEmpty().allSatisfy(
                name -> assertThatCode(() -> ApplicationStatus.valueOf(name)).doesNotThrowAnyException());
    }

    @Test
    void calledProcessesExistAndKnowTheCase() {
        var processKeys = all(Process.class).stream().map(Process::getId).toList();

        assertThat(all(CallActivity.class)).isNotEmpty().allSatisfy(call -> {
            assertThat(processKeys).contains(call.getCalledElement());
            assertThat(call.getExtensionElements().getElementsQuery().filterByType(OperatonIn.class).list())
                    .as("business key passed on by %s", call.getId())
                    .anySatisfy(in -> assertThat(in.getOperatonBusinessKey())
                            .isEqualTo("#{execution.processBusinessKey}"));
        });
    }

    @Test
    void everyErrorIsCaughtSomewhere() {
        assertThat(errorCodes(EndEvent.class)).isNotEmpty().isSubsetOf(errorCodes(BoundaryEvent.class));
    }

    @Test
    void everyEscalationIsCaughtSomewhere() {
        assertThat(escalationCodes(ThrowEvent.class)).isNotEmpty().isSubsetOf(escalationCodes(BoundaryEvent.class));
    }

    @Test
    void everyDecisionExistsAndIsUsed() throws IOException {
        var decisions = new TreeSet<String>();
        var used = all(BusinessRuleTask.class).stream()
                .map(BusinessRuleTask::getOperatonDecisionRef)
                .collect(Collectors.toCollection(TreeSet::new));
        for (var file : resources.getResources("classpath:dmn/*.dmn")) {
            var model = Dmn.readModelFromStream(file.getInputStream());
            model.getModelElementsByType(Decision.class).forEach(decision -> decisions.add(decision.getId()));
            // Some decisions are only there for others.
            model.getModelElementsByType(InformationRequirement.class)
                    .forEach(requirement -> used.add(requirement.getRequiredDecision().getId()));
        }

        assertThat(used).isEqualTo(decisions);
    }

    private Set<String> escalationCodes(Class<? extends Event> type) {
        return all(type).stream()
                .flatMap(event -> event.getChildElementsByType(EscalationEventDefinition.class).stream())
                .map(definition -> definition.getEscalation().getEscalationCode())
                .collect(Collectors.toSet());
    }

    private Set<String> errorCodes(Class<? extends Event> type) {
        return all(type).stream()
                .flatMap(event -> event.getChildElementsByType(ErrorEventDefinition.class).stream())
                .map(definition -> definition.getError().getErrorCode())
                .collect(Collectors.toSet());
    }

    @Test
    void stepsWithExternalSideEffectsRunInTheBackground() {
        for (var task : all(ServiceTask.class)) {
            var bean = task.getOperatonDelegateExpression().replaceAll("[${}]", "");
            if (context.findAnnotationOnBean(bean, ExternalSideEffect.class) != null) {
                assertThat(runsInBackground(task)).as("%s runs in the background", task.getId()).isTrue();
            }
        }
    }

    /** The engine ignores "Asynchronous before" on compensation handlers. The event that triggers them counts. */
    private boolean runsInBackground(ServiceTask task) {
        if (!task.isForCompensation()) {
            return task.isOperatonAsyncBefore();
        }
        var triggers = all(ThrowEvent.class).stream()
                .filter(event -> !event.getChildElementsByType(CompensateEventDefinition.class).isEmpty())
                .toList();
        return !triggers.isEmpty() && triggers.stream().allMatch(ThrowEvent::isOperatonAsyncBefore);
    }

    private <T extends ModelElementInstance> List<T> all(Class<T> type) {
        return models.stream().flatMap(model -> model.getModelElementsByType(type).stream()).toList();
    }

    private Set<String> find(Pattern pattern) {
        return pattern.matcher(sources).results()
                .map(match -> match.group(1))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> formKeysInApi(Class<?> type) {
        return Arrays.stream(AnnotatedElementUtils.findMergedAnnotation(type, JsonSubTypes.class).value())
                .map(JsonSubTypes.Type::name)
                .collect(Collectors.toSet());
    }
}

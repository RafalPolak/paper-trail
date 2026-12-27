package io.papertrail.cases.adapter.in.web;

import io.papertrail.api.generated.CasesApi;
import io.papertrail.api.generated.model.CaseDecision;
import io.papertrail.api.generated.model.CaseDetails;
import io.papertrail.api.generated.model.CaseNoteKind;
import io.papertrail.api.generated.model.CasePage;
import io.papertrail.api.generated.model.CaseSummary;
import io.papertrail.api.generated.model.Moratorium;
import io.papertrail.api.generated.model.NewMoratorium;
import io.papertrail.api.generated.model.ProcessView;
import io.papertrail.api.generated.model.RiskLevel;
import io.papertrail.api.generated.model.TimelineEntry;
import io.papertrail.cases.application.CaseDesk;
import io.papertrail.cases.domain.CaseNote;
import io.papertrail.identity.CaseStaffOnly;
import io.papertrail.identity.SignedInUser;
import io.papertrail.permit.Decision;
import io.papertrail.permit.PermitCaseMapper;
import io.papertrail.permit.ProjectDataMapper;
import io.papertrail.permit.Terms;
import io.papertrail.workflow.ProcessViewMapper;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/** Case files for staff, and moratoriums for administrators. */
@RestController
class CaseController implements CasesApi {

    private final CaseDesk desk;
    private final SignedInUser signedInUser;

    CaseController(CaseDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    @CaseStaffOnly
    public ResponseEntity<CasePage> listCases(Boolean open, Integer page, Integer size) {
        var found = desk.list(open, page, size);
        return ResponseEntity.ok(new CasePage(
                found.cases().stream()
                        .map(permitCase -> new CaseSummary(
                                PermitCaseMapper.toApi(permitCase), permitCase.applicant().name()))
                        .toList(),
                found.total()));
    }

    @Override
    @CaseStaffOnly
    public ResponseEntity<CaseDetails> getCase(UUID applicationId) {
        var permitCase = desk.open(applicationId);
        var history = desk.history(applicationId).stream()
                .map(entry -> new TimelineEntry(entry.type(), entry.occurredAt().atOffset(ZoneOffset.UTC))
                        .actor(entry.actor()))
                .toList();
        var terms = permitCase.terms();
        return ResponseEntity.ok(new CaseDetails(
                        PermitCaseMapper.toApi(permitCase),
                        permitCase.applicant().name(),
                        ProjectDataMapper.toApi(permitCase.project()),
                        desk.notes(applicationId).stream().map(CaseController::toApi).toList(),
                        history)
                .riskLevel(terms.map(found -> RiskLevel.valueOf(found.riskLevel().name())).orElse(null))
                .fee(terms.map(Terms::fee).orElse(null))
                .decision(permitCase.decision().map(CaseController::toApi).orElse(null))
                .permit(permitCase.permit().map(PermitCaseMapper::toApi).orElse(null)));
    }

    @Override
    @CaseStaffOnly
    public ResponseEntity<List<ProcessView>> listCaseProcesses(UUID applicationId) {
        return ResponseEntity.ok(ProcessViewMapper.toApi(desk.processes(applicationId)));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Moratorium>> listMoratoriums() {
        return ResponseEntity.ok(desk.latestMoratoriums().stream()
                .map(moratorium -> new Moratorium(
                        moratorium.reason(),
                        moratorium.declaredBy(),
                        moratorium.declaredAt().atOffset(ZoneOffset.UTC)))
                .toList());
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> declareMoratorium(NewMoratorium moratorium) {
        desk.declareMoratorium(moratorium.getReason(), signedInUser.get().username());
        return ResponseEntity.noContent().build();
    }

    private static io.papertrail.api.generated.model.CaseNote toApi(CaseNote note) {
        return new io.papertrail.api.generated.model.CaseNote(
                CaseNoteKind.valueOf(note.kind().name()),
                note.text(),
                note.author(),
                note.writtenAt().atOffset(ZoneOffset.UTC));
    }

    private static CaseDecision toApi(Decision decision) {
        return new CaseDecision(
                        decision.approved(),
                        decision.decidedBy(),
                        decision.decidedAt().atOffset(ZoneOffset.UTC))
                .reason(decision.reason())
                .signedBy(decision.signedBy());
    }
}

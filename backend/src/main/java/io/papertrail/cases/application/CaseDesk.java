package io.papertrail.cases.application;

import static io.papertrail.workflow.ProcessSignal.MORATORIUM_DECLARED;

import io.papertrail.cases.CaseNotebook;
import io.papertrail.cases.NoteKind;
import io.papertrail.cases.domain.CaseNote;
import io.papertrail.cases.domain.CaseNotes;
import io.papertrail.cases.domain.Moratorium;
import io.papertrail.cases.domain.Moratoriums;
import io.papertrail.permit.PermitCase;
import io.papertrail.permit.PermitCases;
import io.papertrail.timeline.Timeline;
import io.papertrail.workflow.ProcessViews.ProcessView;
import io.papertrail.workflow.ProcessViews;
import io.papertrail.workflow.Processes;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Case files, overdue cases and moratoriums. */
@Service
@Transactional
public class CaseDesk implements CaseNotebook {

    private static final Logger LOG = LoggerFactory.getLogger(CaseDesk.class);

    private final PermitCases permitCases;
    private final CaseNotes notes;
    private final Moratoriums moratoriums;
    private final Timeline timeline;
    private final Processes processes;
    private final ProcessViews processViews;
    private final Clock clock;

    CaseDesk(
            PermitCases permitCases,
            CaseNotes notes,
            Moratoriums moratoriums,
            Timeline timeline,
            Processes processes,
            ProcessViews processViews,
            Clock clock) {
        this.permitCases = permitCases;
        this.notes = notes;
        this.moratoriums = moratoriums;
        this.timeline = timeline;
        this.processes = processes;
        this.processViews = processViews;
        this.clock = clock;
    }

    // ---- Staff

    @Transactional(readOnly = true)
    public PermitCases.Page list(boolean open, int page, int size) {
        return permitCases.findSubmitted(open, page, size);
    }

    @Transactional(readOnly = true)
    public PermitCase open(UUID applicationId) {
        return permitCases.getSubmitted(applicationId);
    }

    @Transactional(readOnly = true)
    public List<CaseNote> notes(UUID applicationId) {
        return notes.findByApplicationIdOrderByWrittenAt(applicationId);
    }

    @Transactional(readOnly = true)
    public List<Timeline.Entry> history(UUID applicationId) {
        return timeline.of(applicationId.toString());
    }

    @Transactional(readOnly = true)
    public List<ProcessView> processes(UUID applicationId) {
        return processViews.of(open(applicationId).id().toString());
    }

    // ---- Administrators

    /** Every open case gets a task for a supervisor. The cases themselves go on. */
    public void declareMoratorium(String reason, String admin) {
        var moratorium = moratoriums.save(new Moratorium(reason, admin, clock.instant()));
        LOG.info("{} declared the moratorium {}", admin, moratorium.id());
        processes.broadcast(MORATORIUM_DECLARED, admin, Map.of("moratoriumId", moratorium.id().toString()));
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    public List<Moratorium> latestMoratoriums() {
        return moratoriums.findTop20ByOrderByDeclaredAtDesc();
    }

    // ---- Supervisors

    @Transactional(readOnly = true)
    public Moratorium moratorium(UUID moratoriumId) {
        return moratoriums.findById(moratoriumId).orElseThrow();
    }

    public void assessMoratorium(UUID applicationId, boolean affected, String note, String supervisor) {
        write(
                applicationId,
                affected ? NoteKind.MORATORIUM_AFFECTED : NoteKind.MORATORIUM_NOT_AFFECTED,
                note,
                supervisor);
        timeline.recordInternally(applicationId.toString(), "MORATORIUM_ASSESSED", supervisor);
    }

    public void reviewOverdueCase(UUID applicationId, String note, String supervisor) {
        write(applicationId, NoteKind.OVERDUE_CASE, note, supervisor);
        timeline.recordInternally(applicationId.toString(), "OVERDUE_CASE_REVIEWED", supervisor);
    }

    // ---- Other modules

    @Override
    public void write(UUID applicationId, NoteKind kind, String text, String author) {
        notes.save(new CaseNote(applicationId, kind, text, author, clock.instant()));
    }
}

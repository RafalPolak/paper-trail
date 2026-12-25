package io.papertrail.cases.adapter.out.persistence;

import io.papertrail.cases.domain.CaseNote;
import io.papertrail.cases.domain.CaseNotes;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface JpaCaseNotes extends CaseNotes, Repository<CaseNote, UUID> {}

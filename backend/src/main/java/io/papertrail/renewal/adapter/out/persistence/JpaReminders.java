package io.papertrail.renewal.adapter.out.persistence;

import io.papertrail.renewal.domain.Reminder;
import io.papertrail.renewal.domain.Reminders;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Table {@code renewal_reminder}. */
interface JpaReminders extends Reminders, Repository<Reminder, UUID> {}

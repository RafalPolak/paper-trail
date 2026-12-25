package io.papertrail.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** Every try needs a transaction of its own. Repeating inside the failed one would be useless. */
@SpringJUnitConfig
class RetryOnConflictTest {

    private static final RuntimeException CONFLICT = new OptimisticLockingFailureException("a background step was faster");

    @Autowired
    Desk desk;

    @Autowired
    RecordedTransactions transactions;

    @BeforeEach
    void startOver() {
        desk.reset();
        transactions.log.clear();
    }

    @Test
    void aConflictStartsTheWholeTransactionAgain() {
        desk.failWith(CONFLICT, CONFLICT);

        desk.act();

        assertThat(transactions.log).containsExactly("begin", "rollback", "begin", "rollback", "begin", "commit");
    }

    @Test
    void otherProblemsAreReportedRightAway() {
        desk.failWith(ProblemException.conflict("NOTHING_TO_PAY", "There is nothing to pay right now."));

        assertThatThrownBy(desk::act).hasMessageContaining("nothing to pay");

        assertThat(transactions.log).containsExactly("begin", "rollback");
    }

    @Test
    void itGivesUpWhenTheConflictStays() {
        desk.failWith(CONFLICT, CONFLICT, CONFLICT, CONFLICT);

        assertThatThrownBy(desk::act).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(transactions.log).filteredOn("begin"::equals).hasSize(4);
    }

    /** The same switch as in the application, next to transactions that only get written down. */
    @Configuration
    @EnableTransactionManagement(proxyTargetClass = true)
    @ComponentScan(
            basePackages = "io.papertrail.shared.internal",
            useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(EnableResilientMethods.class))
    static class Setup {

        @Bean
        Desk desk() {
            return new Desk();
        }

        @Bean
        RecordedTransactions transactions() {
            return new RecordedTransactions();
        }
    }

    static class Desk {

        private final Deque<RuntimeException> failures = new ArrayDeque<>();

        public void failWith(RuntimeException... problems) {
            failures.addAll(List.of(problems));
        }

        public void reset() {
            failures.clear();
        }

        @Transactional
        @RetryOnConflict
        public void act() {
            if (!failures.isEmpty()) {
                throw failures.pop();
            }
        }
    }

    static class RecordedTransactions extends AbstractPlatformTransactionManager {

        final List<String> log = new ArrayList<>();

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            log.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            log.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            log.add("rollback");
        }
    }
}

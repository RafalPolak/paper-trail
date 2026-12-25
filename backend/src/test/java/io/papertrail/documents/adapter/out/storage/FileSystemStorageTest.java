package io.papertrail.documents.adapter.out.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.papertrail.documents.application.DocumentProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

class FileSystemStorageTest {

    private static final byte[] CONTENT = {1, 2, 3};

    @TempDir
    Path directory;

    @BeforeEach
    void beginTransaction() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void cleanUp() {
        TransactionSynchronizationManager.clear();
    }

    @Test
    void aStoredFileCanBeReadAgain() throws IOException {
        var storage = storageIn(directory.resolve("new/folder"));

        var key = storage.store(CONTENT);
        commit();

        try (var stored = storage.open(key)) {
            assertThat(stored).hasBinaryContent(CONTENT);
        }
    }

    @Test
    void aRollbackLeavesNoFileBehind() {
        storageIn(directory).store(CONTENT);

        end(TransactionSynchronization.STATUS_ROLLED_BACK);

        assertThat(directory).isEmptyDirectory();
    }

    @Test
    void aDeletedFileSurvivesUntilTheCommit() {
        var storage = storageIn(directory);
        var key = storage.store(CONTENT);
        commit();

        beginTransaction();
        storage.delete(key);
        end(TransactionSynchronization.STATUS_ROLLED_BACK);
        assertThat(directory.resolve(key)).exists();

        beginTransaction();
        storage.delete(key);
        assertThat(directory.resolve(key)).exists();
        commit();
        assertThat(directory.resolve(key)).doesNotExist();
    }

    @Test
    void diskProblemsAreReported() throws IOException {
        var notADirectory = Files.createFile(directory.resolve("file"));

        assertThatThrownBy(() -> storageIn(notADirectory).store(CONTENT)).isInstanceOf(UncheckedIOException.class);
        assertThatThrownBy(() -> storageIn(directory).open("unknown")).isInstanceOf(UncheckedIOException.class);
    }

    private static FileSystemStorage storageIn(Path directory) {
        return new FileSystemStorage(new DocumentProperties(directory, 2));
    }

    private static void commit() {
        end(TransactionSynchronization.STATUS_COMMITTED);
    }

    private static void end(int status) {
        TransactionSynchronizationUtils.triggerAfterCompletion(status);
        TransactionSynchronizationManager.clear();
    }
}

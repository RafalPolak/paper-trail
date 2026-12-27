package io.papertrail.documents.adapter.out.storage;

import io.papertrail.documents.application.DocumentProperties;
import io.papertrail.documents.domain.DocumentStorage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Keeps files in a directory, under random names. File systems have no transactions, so this cleans up
 * after the database has decided: new files go away on a rollback, deleted ones only after a commit.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class FileSystemStorage implements DocumentStorage {

    private static final Logger LOG = LoggerFactory.getLogger(FileSystemStorage.class);

    private final Path directory;

    FileSystemStorage(DocumentProperties properties) {
        this.directory = properties.directory();
    }

    @Override
    public String store(byte[] content) {
        var key = UUID.randomUUID().toString();
        try {
            Files.createDirectories(directory);
            Files.write(directory.resolve(key), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        removeIf(TransactionSynchronization.STATUS_ROLLED_BACK, key);
        LOG.debug("Stored {} bytes as {}", content.length, key);
        return key;
    }

    @Override
    public InputStream open(String key) {
        try {
            return Files.newInputStream(directory.resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        removeIf(TransactionSynchronization.STATUS_COMMITTED, key);
    }

    private void removeIf(int expectedStatus, String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == expectedStatus) {
                    remove(key);
                }
            }
        });
    }

    /** The database has already decided, so a problem here can't change the outcome any more. */
    private void remove(String key) {
        try {
            Files.deleteIfExists(directory.resolve(key));
            LOG.debug("Removed {}", key);
        } catch (IOException e) {
            LOG.warn("Couldn't remove the file {}. Nobody needs it any more, so delete it by hand", key, e);
        }
    }
}

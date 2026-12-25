package io.papertrail.documents.domain;

import java.io.InputStream;

/** Where the files are. Follows the current transaction: what it rolls back leaves no files behind. */
public interface DocumentStorage {

    /** @return key to find the file again */
    String store(byte[] content);

    InputStream open(String key);

    void delete(String key);
}

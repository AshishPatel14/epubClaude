package com.ebookconverter.service.recovery;

import com.ebookconverter.model.Book;

import java.nio.file.Path;

/**
 * Strategy interface for document recovery operations.
 */
public interface RecoveryStrategy {

    /**
     * Attempt to recover a corrupt or damaged file.
     *
     * @param filePath path to the damaged file
     * @param partialBook book model partially populated before failure
     * @return best-effort Book (may still be incomplete but never null)
     */
    Book recover(Path filePath, Book partialBook);

    /**
     * Returns true if this strategy can attempt recovery on the given file.
     */
    boolean canRecover(Path filePath);
}

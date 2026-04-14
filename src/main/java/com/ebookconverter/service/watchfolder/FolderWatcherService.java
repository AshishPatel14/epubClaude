package com.ebookconverter.service.watchfolder;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.model.enums.OutputFormat;
import com.ebookconverter.service.queue.ConversionQueueManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.EnumSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Watches a folder for new files and automatically submits conversion jobs.
 * Supports recursive watching and configurable output format.
 */
public class FolderWatcherService {

    private static final Logger log = LoggerFactory.getLogger(FolderWatcherService.class);

    private final ConversionQueueManager queueManager;
    private WatchService watchService;
    private ExecutorService watchThread;

    private Path watchDirectory;
    private Path outputDirectory;
    private OutputFormat targetFormat;
    private volatile boolean watching = false;
    private Consumer<Path> onFileDetected;

    public FolderWatcherService(ConversionQueueManager queueManager) {
        this.queueManager = queueManager;
    }

    public void startWatching(Path directory, Path outputDir, OutputFormat targetFormat) throws IOException {
        if (watching) stopWatching();

        this.watchDirectory = directory;
        this.outputDirectory = outputDir;
        this.targetFormat = targetFormat;

        watchService = FileSystems.getDefault().newWatchService();
        registerAll(directory);

        watching = true;
        watchThread = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "folder-watcher");
            t.setDaemon(true);
            return t;
        });

        watchThread.submit(this::watchLoop);
        log.info("Folder watcher started: {} → {}", directory, targetFormat);
    }

    public void stopWatching() {
        watching = false;
        if (watchService != null) {
            try { watchService.close(); } catch (IOException ignored) {}
        }
        if (watchThread != null) {
            watchThread.shutdown();
        }
        log.info("Folder watcher stopped");
    }

    public boolean isWatching() {
        return watching;
    }

    public void setOnFileDetected(Consumer<Path> callback) {
        this.onFileDetected = callback;
    }

    // -------------------------------------------------------------------------

    private void registerAll(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, java.nio.file.attribute.BasicFileAttributes attrs)
                    throws IOException {
                dir.register(watchService,
                        StandardWatchEventKinds.ENTRY_CREATE,
                        StandardWatchEventKinds.ENTRY_MODIFY);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void watchLoop() {
        while (watching) {
            WatchKey key;
            try {
                key = watchService.take();
            } catch (InterruptedException | ClosedWatchServiceException e) {
                return;
            }

            for (WatchEvent<?> event : key.pollEvents()) {
                WatchEvent.Kind<?> kind = event.kind();
                if (kind == StandardWatchEventKinds.OVERFLOW) continue;

                @SuppressWarnings("unchecked")
                WatchEvent<Path> pathEvent = (WatchEvent<Path>) event;
                Path dir = (Path) key.watchable();
                Path fullPath = dir.resolve(pathEvent.context());

                if (Files.isDirectory(fullPath)) {
                    try { registerAll(fullPath); } catch (IOException ignored) {}
                    continue;
                }

                if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
                    handleNewFile(fullPath);
                }
            }

            boolean valid = key.reset();
            if (!valid) break;
        }
    }

    private void handleNewFile(Path filePath) {
        // Wait briefly for file to finish writing
        try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        String ext = getExtension(filePath);
        InputFormat format = InputFormat.fromExtension(ext);
        if (format == InputFormat.UNKNOWN) {
            log.debug("Ignoring unrecognized file: {}", filePath.getFileName());
            return;
        }

        log.info("Folder watcher detected new file: {}", filePath);

        if (onFileDetected != null) onFileDetected.accept(filePath);

        ConversionJob job = new ConversionJob(filePath, targetFormat, outputDirectory);
        job.setShouldValidate(true);
        job.setShouldRepair(true);
        queueManager.submit(job);
    }

    private String getExtension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase() : "";
    }
}

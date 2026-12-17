package com.pharmaguide360.storage;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/**
 * Saves and loads the {@link Database} with Java serialization.
 * Safety measures: the data is written to a temporary file first and then moved over the real file,
 * the previous version is kept as a ".bak" backup, and loading only accepts the application's own
 * classes plus java.base classes (serialization filter).
 */
public class DataStorage {
    private static final String FILTER =
            "maxdepth=200;maxrefs=2000000;com.pharmaguide360.**;java.base/*;!*";

    private final Path file;

    public DataStorage(Path file) {
        this.file = file.toAbsolutePath();
    }

    public Path getFile() {
        return file;
    }

    public Path getBackupFile() {
        return file.resolveSibling(file.getFileName() + ".bak");
    }

    private Path getTempFile() {
        return file.resolveSibling(file.getFileName() + ".tmp");
    }

    /** Writes the database safely; the old file is never damaged by a failed write. */
    public void save(Database database) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = getTempFile();
        try (OutputStream raw = Files.newOutputStream(temp, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
             ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(raw))) {
            out.writeObject(database);
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw new IOException("Could not write data file: " + e.getMessage(), e);
        }
        if (Files.exists(file)) {
            Files.copy(file, getBackupFile(), StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Writes the database to {@code target} via temp + atomic move without modifying {@code .bak}. */
    public void writeToTargetAtomically(Path target, Database database) throws IOException {
        Path absoluteTarget = target.toAbsolutePath();
        Files.createDirectories(absoluteTarget.getParent());
        Path temp = absoluteTarget.resolveSibling(absoluteTarget.getFileName() + ".tmp");
        try (OutputStream raw = Files.newOutputStream(temp, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
             ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(raw))) {
            out.writeObject(database);
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw new IOException("Could not write data file: " + e.getMessage(), e);
        }
        try {
            Files.move(temp, absoluteTarget, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, absoluteTarget, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Validates and loads an arbitrary serialized database file without modifying active state. */
    public Database loadVerified(Path source) throws IOException {
        if (source == null || !Files.exists(source) || !Files.isRegularFile(source)) {
            throw new IOException("Backup file does not exist: " + source);
        }
        return readFrom(source.toAbsolutePath());
    }

    /**
     * Loads the database. Returns an empty Optional when no data file exists yet.
     * If the main file is damaged the backup file is tried; if that fails too an IOException is thrown.
     */
    public Optional<Database> load() throws IOException {
        boolean mainExists = Files.exists(file);
        boolean backupExists = Files.exists(getBackupFile());
        if (!mainExists && !backupExists) {
            return Optional.empty();
        }
        IOException mainFailure = null;
        if (mainExists) {
            try {
                return Optional.of(readFrom(file));
            } catch (IOException e) {
                mainFailure = e;
            }
        }
        if (backupExists) {
            try {
                return Optional.of(readFrom(getBackupFile()));
            } catch (IOException e) {
                throw new IOException("Data file and backup are unreadable: " + e.getMessage(), e);
            }
        }
        throw mainFailure;
    }

    /** Moves a damaged data file aside (never deletes it) so a fresh database can be created. */
    public void quarantineCorruptFiles() throws IOException {
        String stamp = String.valueOf(System.currentTimeMillis());
        for (Path p : new Path[] {file, getBackupFile()}) {
            if (Files.exists(p)) {
                Files.move(p, p.resolveSibling(p.getFileName() + ".corrupt-" + stamp),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private Database readFrom(Path source) throws IOException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(source)))) {
            in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(FILTER));
            Object object = in.readObject();
            if (!(object instanceof Database)) {
                throw new InvalidObjectException("File does not contain a PharmaGuide 360 database.");
            }
            return (Database) object;
        } catch (ClassNotFoundException | ClassCastException e) {
            throw new IOException("Data file has an unexpected format: " + e.getMessage(), e);
        }
    }
}

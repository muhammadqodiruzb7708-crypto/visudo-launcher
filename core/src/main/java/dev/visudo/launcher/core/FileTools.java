package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;

/** File helpers. Names that come from the internet always go through {@link #inside} or {@link #fileName}. */
final class FileTools {
    private FileTools() {
    }

    /** Resolves a relative name and refuses one that would leave the folder. */
    static Path inside(Path dir, String name) throws IOException {
        try {
            Path base = dir.toAbsolutePath().normalize();
            Path p = base.resolve(name).normalize();
            if (p.startsWith(base) && !p.equals(base)) {
                return p;
            }
        } catch (InvalidPathException e) {
            throw new IOException("bad file name: " + name, e);
        }
        throw new IOException("bad file name: " + name);
    }

    /** A single file name without folders. */
    static String fileName(String name) throws IOException {
        if (name == null || name.isBlank() || name.equals(".") || name.equals("..") || name.matches(".*[/\\\\:*?\"<>|\\x00-\\x1f].*")) {
            throw new IOException("bad file name: " + name);
        }
        return name;
    }

    /** Writes a file that only this user of the computer may read. */
    static void writePrivate(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.deleteIfExists(part);
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(part, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        Files.writeString(part, text);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static void copyTree(Path from, Path to, Progress progress) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                progress.check();
                if (!file.getFileName().toString().equals("session.lock")) {
                    Files.copy(file, to.resolve(from.relativize(file).toString()), StandardCopyOption.COPY_ATTRIBUTES);
                    progress.add(attrs.size());
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static long treeSize(Path dir) throws IOException {
        long[] sum = {0};
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                sum[0] += attrs.size();
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                return FileVisitResult.CONTINUE;
            }
        });
        return sum[0];
    }

    /** True for a file written within the last hours. */
    static boolean fresh(Path file, int hours) throws IOException {
        if (!Files.isRegularFile(file)) {
            return false;
        }
        long age = System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis();
        return age >= 0 && age < hours * 3600_000L;
    }
}

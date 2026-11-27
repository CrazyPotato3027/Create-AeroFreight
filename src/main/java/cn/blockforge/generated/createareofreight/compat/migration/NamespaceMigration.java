// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.migration;

import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/** Explicit registry aliases and recoverable file migration; never rewrites arbitrary player text. */
public final class NamespaceMigration {
    public static final String OLD = "create_areofreight";
    public static final String CURRENT = "create_aerofreight";
    private static final Logger LOGGER = LogUtils.getLogger();
    private NamespaceMigration() {}

    public static ResourceLocation canonical(ResourceLocation id) {
        return id != null && OLD.equals(id.getNamespace())
                ? ResourceLocation.fromNamespaceAndPath(CURRENT, id.getPath()) : id;
    }

    public static String canonicalId(String id) {
        return id != null && id.startsWith(OLD + ":") ? CURRENT + id.substring(OLD.length()) : id;
    }

    public static void aliases(DeferredRegister<?> register) {
        for (var entry : register.getEntries()) {
            ResourceLocation target = entry.getId();
            if (CURRENT.equals(target.getNamespace()))
                register.addAlias(ResourceLocation.fromNamespaceAndPath(OLD, target.getPath()), target);
        }
    }

    /** Called before level construction, including dynamic worldgen registries. */
    public static void aliases(Registry<?> registry) {
        for (ResourceLocation id : List.copyOf(registry.keySet())) {
            if (CURRENT.equals(id.getNamespace())) {
                ResourceLocation legacy = ResourceLocation.fromNamespaceAndPath(OLD, id.getPath());
                if (!registry.containsKey(legacy) && registry.resolve(legacy).equals(legacy)) registry.addAlias(legacy, id);
            }
        }
    }

    public static void migrateConfig(Path root) {
        try {
            if (!Files.isDirectory(root)) return;
            List<Path> candidates = new ArrayList<>();
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path dir, java.nio.file.attribute.BasicFileAttributes attrs) {
                    String name = dir.getFileName().toString();
                    return name.equals("backups") || name.equals("migration-backups") ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFile(Path file, java.nio.file.attribute.BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() && file.getFileName().toString().startsWith(OLD) && file.toString().endsWith(".toml")) candidates.add(file);
                    return FileVisitResult.CONTINUE;
                }
            });
            for (Path file : candidates) {
                try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { new TomlParser().parse(reader); }
                Path target = file.resolveSibling(file.getFileName().toString().replace(OLD, CURRENT));
                migrateFile(root, file, target, true);
            }
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Namespace configuration migration failed; original files are preserved", exception);
        }
    }

    /** Copy only this mod's SavedData files, without loading chunks or modifying Sable storage. */
    public static void migrateWorld(Path root) {
        try {
            List<Path> dataDirs = new ArrayList<>(List.of(root.resolve("data"), root.resolve("DIM-1/data"), root.resolve("DIM1/data")));
            Path dimensions = root.resolve("dimensions");
            if (Files.isDirectory(dimensions)) Files.walkFileTree(dimensions, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path dir, java.nio.file.attribute.BasicFileAttributes attrs) {
                    String name = dir.getFileName().toString();
                    if (name.equals("data")) { dataDirs.add(dir); return FileVisitResult.SKIP_SUBTREE; }
                    return List.of("region", "entities", "poi", "sublevels").contains(name) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }
            });
            for (Path dir : dataDirs) {
                if (!Files.isDirectory(dir)) continue;
                try (var stream = Files.list(dir)) {
                    for (Path old : stream.filter(Files::isRegularFile).filter(f -> f.getFileName().toString().startsWith(OLD + "_")
                            && f.toString().endsWith(".dat")).toList()) {
                        Path target = old.resolveSibling(old.getFileName().toString().replace(OLD, CURRENT));
                        migrateFile(root, old, target, false);
                    }
                }
            }
        } catch (IOException exception) { throw new IllegalStateException("Namespace SavedData migration failed; refusing to start with empty data", exception); }
    }

    private static void migrateFile(Path root, Path old, Path target, boolean archiveOld) throws IOException {
        if (Files.exists(target)) {
            if (Files.mismatch(old, target) != -1) {
                LOGGER.warn("Namespace migration conflict: retaining both {}; {}; new filename takes precedence", old, target);
                return;
            }
        } else {
            Path backup = root.resolve("migration-backups/namespace-v1").resolve(root.relativize(old));
            Files.createDirectories(backup.getParent());
            if (!Files.exists(backup)) Files.copy(old, backup);
            Path temporary = Files.createTempFile(target.getParent(), ".aerofreight-migration-", ".tmp");
            try {
                Files.copy(old, temporary, StandardCopyOption.REPLACE_EXISTING);
                if (Files.mismatch(old, temporary) != -1) throw new IOException("Migration copy verification failed: " + old);
                try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException exception) { Files.move(temporary, target); }
            } finally { Files.deleteIfExists(temporary); }
            LOGGER.info("Namespace migration: {} -> {}", old, target);
        }
        if (archiveOld) {
            Path backup = root.resolve("migration-backups/namespace-v1").resolve(root.relativize(old));
            if (Files.exists(backup) && Files.mismatch(old, backup) == -1) Files.delete(old);
        }
    }
}

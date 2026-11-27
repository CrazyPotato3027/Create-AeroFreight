// SPDX-License-Identifier: MPL-2.0

import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Executes the production client cache with lightweight entity lifecycle fixtures. */
public final class BlazeBurnerFreightStateRegression {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        Path temp = Files.createTempDirectory("aerofreight-burner-cache-");
        try {
            Path entity = temp.resolve("net/minecraft/world/level/block/entity/BlockEntity.java");
            Files.createDirectories(entity.getParent());
            Files.writeString(entity, """
                    package net.minecraft.world.level.block.entity;
                    public class BlockEntity {
                        private boolean removed;
                        public boolean isRemoved() { return removed; }
                        public void setRemoved() { removed = true; }
                    }
                    """);
            Path scenario = temp.resolve("BurnerCacheScenario.java");
            Files.writeString(scenario, """
                    import cn.blockforge.generated.createareofreight.client.BlazeBurnerFreightClientState;
                    import net.minecraft.world.level.block.entity.BlockEntity;
                    public class BurnerCacheScenario {
                        static void check(boolean value, String message) {
                            if (!value) throw new AssertionError(message);
                        }
                        public static void main(String[] args) {
                            var old = new BlockEntity();
                            var replacement = new BlockEntity();
                            BlazeBurnerFreightClientState.update(old, true);
                            check(BlazeBurnerFreightClientState.isBound(old), "binding was not recorded");
                            check(!BlazeBurnerFreightClientState.isBound(replacement),
                                    "new entity inherited the previous entity's state");
                            old.setRemoved();
                            check(!BlazeBurnerFreightClientState.isBound(old), "removed entity still renders");
                            BlazeBurnerFreightClientState.update(replacement, true);
                            BlazeBurnerFreightClientState.remove(old);
                            check(BlazeBurnerFreightClientState.isBound(replacement),
                                    "late old-entity cleanup cleared replacement binding");
                            BlazeBurnerFreightClientState.update(replacement, false);
                            check(!BlazeBurnerFreightClientState.isBound(replacement),
                                    "explicit unbound update did not clear the cache");
                            BlazeBurnerFreightClientState.update(old, true);
                            check(!BlazeBurnerFreightClientState.isBound(old),
                                    "late packet reactivated a removed entity");
                            var other = new BlockEntity();
                            BlazeBurnerFreightClientState.update(other, true);
                            check(BlazeBurnerFreightClientState.isBound(other), "unrelated binding lost");
                            BlazeBurnerFreightClientState.remove(other);
                            check(!BlazeBurnerFreightClientState.isBound(other), "lifecycle cleanup failed");
                        }
                    }
                    """);
            int result = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                    "--release", "21", "-d", temp.toString(), "-classpath", temp.toString(),
                    entity.toString(), scenario.toString(), root.resolve("src/main/java/cn/blockforge/generated/"
                            + "createareofreight/client/BlazeBurnerFreightClientState.java").toString());
            if (result != 0) throw new AssertionError("cache fixture compilation failed");
            try (var loader = new URLClassLoader(new java.net.URL[]{temp.toUri().toURL()},
                    ClassLoader.getPlatformClassLoader())) {
                loader.loadClass("BurnerCacheScenario").getMethod("main", String[].class)
                        .invoke(null, (Object) new String[0]);
            }
            System.out.println("Burner cache: replacement, late cleanup, unbinding and removal checks passed.");
        } finally {
            try (var paths = Files.walk(temp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}

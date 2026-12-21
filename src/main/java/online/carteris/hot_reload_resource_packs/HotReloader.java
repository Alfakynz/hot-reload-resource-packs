package online.carteris.hot_reload_resource_packs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import online.carteris.hot_reload_resource_packs.config.Config;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.concurrent.TimeUnit;

public class HotReloader extends Thread {
    static Logger logger;
    static Minecraft minecraft_client;
    static Path resource_packs_path;
    public static long lastResourcifyCloseTime = 0;
    private static final long RESOURCIFY_COOLDOWN_MS = 3000;

    private long reloadDeadline = -1;

    public void run() {
        logger.info("Watching for changes in {}", resource_packs_path);
        var default_fs = FileSystems.getDefault();

        try (var watch_service = default_fs.newWatchService()) {
            // watch the resourcepacks folder for changes
            registerPath(watch_service, resource_packs_path);

            // recursively visit the preexisting directories and watch them for changes too
            Files.walkFileTree(resource_packs_path, new SimpleFileVisitor<>() {
                @Override
                public @NotNull FileVisitResult preVisitDirectory(@NotNull Path dir, @NotNull BasicFileAttributes attrs) {
                    registerPath(watch_service, dir);
                    return FileVisitResult.CONTINUE;
                }
            });

            // watch for file events until the thread is interrupted (until the game closes)
            while (!Thread.currentThread().isInterrupted()) {
                watchFileEvents(watch_service);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.info("Stopped watching for file changes");
        } catch (UnsupportedOperationException e) {
            logger.error("The filesystem doesn't support watching for file changes");
            throw new RuntimeException(e);
        } catch (IOException e) {
            logger.error("IO error while trying to engage filesystem watching: {}", e.getLocalizedMessage());
            throw new RuntimeException(e);
        }
    }

    void watchFileEvents(WatchService watch_service) throws InterruptedException {
        WatchKey watch_key;

        if (reloadDeadline < 0) {
            watch_key = watch_service.take();
        } else {
            long remaining = reloadDeadline - System.currentTimeMillis();
            watch_key = remaining > 0 ? watch_service.poll(remaining, TimeUnit.MILLISECONDS) : null;
        }

        if (watch_key == null) {
            reloadDeadline = -1;
            triggerReload();
            return;
        }

        boolean changed = false;

        // handle file events that occur in one of our registered directories
        for (WatchEvent<?> event : watch_key.pollEvents()) {
            if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                changed = true;
                continue;
            }
            handleFileEvent(watch_service, watch_key, event);
            changed = true;
        }

        // let the watch service know that we're done handling events for this directory
        watch_key.reset();

        if (changed && Config.INSTANCE.enable) {
            int delay = Config.INSTANCE.reloadDelay;
            reloadDeadline = System.currentTimeMillis() + delay;
        }
    }

    private void triggerReload() {
        if (!Config.INSTANCE.enable) return;

        minecraft_client.execute(() -> {
            boolean resourcifyRecentlyOpen =
                    (System.currentTimeMillis() - lastResourcifyCloseTime) < RESOURCIFY_COOLDOWN_MS;

            if (!isResourcifyScreen(minecraft_client.screen) && !resourcifyRecentlyOpen) {
                minecraft_client.reloadResourcePacks();
            }
        });
    }

    static boolean isResourcifyScreen(Screen screen) {
        if (screen == null) return false;
        String name = screen.getClass().getName();
        return name.equals("dev.dediamondpro.resourcify.gui.projectpage.ProjectScreen")
                || name.equals("dev.dediamondpro.resourcify.gui.browsepage.BrowseScreen")
                || name.equals("dev.dediamondpro.resourcify.gui.update.UpdateGui");
    }

    void handleFileEvent(WatchService watch_service, WatchKey watch_key, WatchEvent<?> event) {
        // this looks weird, but we're essentially joining the watched path (.minecraft/resourcepacks/xyz) with the ...
        // ... name of the file that had an event occur. Trying to get the absolute path of the file on its own ...
        // ... using event.context().toAbsolutePath() will give us the wrong path for some reason.
        Path context = (Path) event.context();
        Path baseDir = (Path) watch_key.watchable();
        Path path = baseDir.resolve(context).toAbsolutePath();

        // register any new directories to be watched
        if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE && path.toFile().isDirectory()) {
            registerPath(watch_service, path);
        }
    }

    void registerPath(WatchService watch_service, Path path) {
        try {
            // Ensure resourcepacks path exists by creating it if it doesn't.
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                logger.info("Created missing resourcepacks directory: {}", path);
            }

            path.register(
                    watch_service,
                    StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY,
                    StandardWatchEventKinds.ENTRY_DELETE
            );
        } catch (IOException e) {
            logger.error("IO error while watching path ({}): {}", path, e.getLocalizedMessage());
            throw new RuntimeException(e);
        }
    }

    private static void onScreenInit(ScreenEvent.Init.Pre event) {
        if (isResourcifyScreen(event.getScreen())) {
            lastResourcifyCloseTime = System.currentTimeMillis();
        }
    }

    public HotReloader(Minecraft minecraft_client, Logger logger, Path resource_packs_path) {
        super();

        MinecraftForge.EVENT_BUS.addListener(HotReloader::onScreenInit);

        HotReloader.minecraft_client = minecraft_client;
        HotReloader.resource_packs_path = resource_packs_path;
        HotReloader.logger = logger;
    }
}

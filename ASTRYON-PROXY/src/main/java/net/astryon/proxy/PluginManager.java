package net.astryon.proxy;

import net.astryon.proxy.api.AstryonPlugin;
import net.astryon.proxy.api.HandshakeEvent;
import net.astryon.proxy.api.ProxyContext;

import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Stream;

/** Loads native extensions through Java's ServiceLoader mechanism. */
final class PluginManager implements AutoCloseable {
    private final Path directory;
    private final ProxyContext context;
    private final List<AstryonPlugin> plugins = new ArrayList<>();
    private final List<URLClassLoader> classLoaders = new ArrayList<>();

    PluginManager(Path directory, ProxyContext context) {
        this.directory = directory;
        this.context = context;
    }

    void load() throws IOException {
        Files.createDirectories(directory);
        try (Stream<Path> files = Files.list(directory)) {
            for (Path jar : files.filter(path -> path.toString().endsWith(".jar")).sorted().toList()) {
                loadJar(jar);
            }
        }
        context.log("Loaded " + plugins.size() + " native extension(s).");
    }

    private void loadJar(Path jar) {
        URLClassLoader loader = null;
        try {
            loader = new URLClassLoader(new java.net.URL[]{jar.toUri().toURL()},
                    AstryonPlugin.class.getClassLoader());
            int loaded = 0;
            for (AstryonPlugin plugin : ServiceLoader.load(AstryonPlugin.class, loader)) {
                plugin.onEnable(context);
                plugins.add(plugin);
                loaded++;
                context.log("Enabled " + plugin.name() + " from " + jar.getFileName());
            }
            if (loaded == 0) {
                loader.close();
            } else {
                classLoaders.add(loader);
            }
        } catch (Throwable failure) {
            context.log("Could not load " + jar.getFileName() + ": " + failure.getMessage());
            if (loader != null) {
                try { loader.close(); } catch (IOException ignored) { }
            }
        }
    }

    void onHandshake(HandshakeEvent event) {
        for (AstryonPlugin plugin : plugins) {
            try {
                plugin.onHandshake(event);
            } catch (Throwable failure) {
                context.log("Extension " + plugin.name() + " failed during handshake: " + failure.getMessage());
            }
        }
    }

    @Override
    public void close() {
        for (int i = plugins.size() - 1; i >= 0; i--) {
            AstryonPlugin plugin = plugins.get(i);
            try { plugin.onDisable(); }
            catch (Throwable failure) {
                context.log("Extension " + plugin.name() + " failed during shutdown: " + failure.getMessage());
            }
        }
        for (URLClassLoader loader : classLoaders) {
            try { loader.close(); } catch (IOException ignored) { }
        }
        plugins.clear();
        classLoaders.clear();
    }
}
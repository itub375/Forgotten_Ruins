package de.patrick.forgottenruins.pack;

import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Bringt das Pflicht-Ressourcenpaket zu den Spielern.
 * Das Paket liegt im Plugin-Jar und wird beim Start nach plugins/ForgottenRuins/ kopiert.
 * Modus "self-host" stellt es ueber einen kleinen eingebauten Webserver bereit, "url" nutzt einen externen Link.
 */
public final class ResourcePackService implements Listener {

    public static final String FILE_NAME = "forgotten_ruins_resourcepack.zip";

    private final JavaPlugin plugin;
    private HttpServer server;
    private byte[] bytes;
    private String sha1;
    private URI uri;
    private UUID packId;
    private boolean required;
    private Component prompt;

    public ResourcePackService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() throws IOException {
        ConfigurationSection cfg = this.plugin.getConfig().getConfigurationSection("resource-pack");
        String mode = cfg == null ? "self-host" : cfg.getString("mode", "self-host");
        this.required = cfg == null || cfg.getBoolean("required", true);
        this.prompt = Component.text(cfg == null ? "" : cfg.getString("prompt", ""), NamedTextColor.GRAY);

        try (InputStream in = this.plugin.getResource(FILE_NAME)) {
            if (in == null) throw new IOException(FILE_NAME + " fehlt im Plugin-Jar");
            this.bytes = in.readAllBytes();
        }
        Path copy = this.plugin.getDataFolder().toPath().resolve(FILE_NAME);
        Files.createDirectories(copy.getParent());
        Files.write(copy, this.bytes);
        this.sha1 = sha1Hex(this.bytes);
        this.packId = UUID.nameUUIDFromBytes(("forgotten_ruins:" + this.sha1).getBytes(StandardCharsets.UTF_8));

        switch (mode) {
            case "off" -> {
                this.plugin.getLogger().info("Ressourcenpaket: Versand aus (mode: off). Datei: " + copy);
                return;
            }
            case "url" -> {
                String url = cfg.getString("url", "");
                if (url.isBlank()) {
                    this.plugin.getLogger().warning("Ressourcenpaket: mode 'url', aber keine url gesetzt. Es wird nichts verschickt.");
                    return;
                }
                this.uri = URI.create(url);
            }
            default -> startServer(cfg);
        }
        this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
        this.plugin.getLogger().info("Ressourcenpaket: " + this.uri + " (SHA-1 " + this.sha1 + ", Pflicht: " + this.required + ")");
    }

    private void startServer(ConfigurationSection cfg) throws IOException {
        int port = cfg == null ? 8164 : cfg.getInt("self-host.port", 8164);
        String address = cfg == null ? "" : cfg.getString("self-host.public-address", "");
        if (address == null || address.isBlank()) address = this.plugin.getServer().getIp();
        if (address == null || address.isBlank()) {
            address = "localhost";
            this.plugin.getLogger().warning("Ressourcenpaket: keine public-address gesetzt, nehme 'localhost'. "
                    + "Das funktioniert nur, wenn Minecraft auf demselben Rechner wie der Server laeuft.");
        }
        String path = "/" + FILE_NAME;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext(path, exchange -> {
            try (exchange) {
                if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                exchange.getResponseHeaders().add("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, this.bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(this.bytes);
                }
            }
        });
        this.server.setExecutor(Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "ForgottenRuins-ResourcePack");
            t.setDaemon(true);
            return t;
        }));
        this.server.start();
        // ?h= aendert die Adresse bei jedem neuen Paket, damit kein Client eine alte Version aus dem Cache nimmt.
        this.uri = URI.create("http://" + address + ":" + port + path + "?h=" + this.sha1.substring(0, 12));
    }

    public void stop() {
        if (this.server != null) {
            this.server.stop(0);
            this.server = null;
        }
    }

    public void send(Player player) {
        if (this.uri == null) return;
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(this.packId, this.uri, this.sha1);
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(info)
                .required(this.required)
                .prompt(this.prompt)
                .replace(false)
                .build());
    }

    public URI uri() {
        return this.uri;
    }

    public String sha1() {
        return this.sha1;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        send(event.getPlayer());
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        if (!this.packId.equals(event.getID())) return;
        Player p = event.getPlayer();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> this.plugin.getLogger().info(p.getName() + ": Ressourcenpaket geladen");
            case DECLINED -> this.plugin.getLogger().info(p.getName() + ": Ressourcenpaket abgelehnt");
            case FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> {
                this.plugin.getLogger().warning(p.getName() + ": Ressourcenpaket fehlgeschlagen (" + event.getStatus()
                        + "). Adresse erreichbar? " + this.uri);
                if (this.required) {
                    p.kick(Component.text("Das Ressourcenpaket von Forgotten Ruins konnte nicht geladen werden.\n"
                            + "Bitte dem Server-Admin Bescheid geben.", NamedTextColor.RED));
                }
            }
            default -> { }
        }
    }

    private static String sha1Hex(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

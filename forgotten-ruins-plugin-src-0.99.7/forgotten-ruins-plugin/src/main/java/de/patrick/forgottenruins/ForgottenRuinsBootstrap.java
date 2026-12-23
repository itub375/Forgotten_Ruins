package de.patrick.forgottenruins;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;

/**
 * Laeuft vor dem Serverstart und meldet das mitgebrachte Datapack (Ordner {@code datapack/} im Jar) an.
 * Dadurch muss niemand ein Datapack in den Welt-Ordner legen.
 */
public final class ForgottenRuinsBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, event -> {
            try {
                URI uri = Objects.requireNonNull(ForgottenRuinsBootstrap.class.getResource("/datapack")).toURI();
                event.registrar().discoverPack(uri, "data", configurer -> configurer
                        .title(Component.text("Forgotten Ruins"))
                        .autoEnableOnServerStart(true));
            } catch (URISyntaxException | IOException e) {
                throw new IllegalStateException("Forgotten Ruins: Datapack konnte nicht geladen werden", e);
            }
        });
    }
}

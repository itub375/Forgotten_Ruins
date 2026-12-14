package de.patrick.forgottenruins.boss;

import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.joml.Matrix4f;

/**
 * TP10/TP11: Todesanimation eines Mini-Bosses (Michael: {@link MichaelDeath}, Behemoth: {@link BehemothDeath}). Am Ende
 * bleibt seine Waffe als Ueberrest stehen; daraus macht der Ort mit {@link BossRemnants} die Beutetruhe.
 */
public interface MiniBossDeath {

    /** Jeden Tick; {@code true}, sobald nur noch die Waffe da ist. */
    boolean tick();

    /** Ablauf beenden (regulaer oder beim Abschalten); danach die Waffe als Ueberrest aufstellen. */
    void handOver(boolean shuttingDown);

    boolean test();

    Location modelAt();

    Location remnantBase();

    Key remnantModel();

    Matrix4f remnantMatrix();

    float remnantWidth();

    float remnantHeight();
}

package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Platzhalter-Boss aus Phase 6.4: ein grosser Diener mit mehreren Faehigkeiten. Bleibt fuer Satan bis 6.6. */
final class ServantBoss implements ArenaBoss {

    private final Servant servant;
    private final ServantManager servants;
    private final DimensionKind kind;

    ServantBoss(Servant servant, ServantManager servants, DimensionKind kind) {
        this.servant = servant;
        this.servants = servants;
        this.kind = kind;
    }

    @Override
    public LivingEntity body() {
        return this.servant.body();
    }

    @Override
    public void setPhase(int phase, int pauseTicks, double speed) {
        this.servant.setAbilities(BossFight.placeholderAbilities(phase, this.kind), pauseTicks);
        AttributeInstance s = this.servant.body().getAttribute(Attribute.MOVEMENT_SPEED);
        if (s != null) s.setBaseValue(speed);
    }

    @Override
    public void tick(List<Player> participants) {
        // Der Diener tickt im ServantManager.
    }

    @Override
    public void slam(double radiusFactor) {
        this.servant.slam(radiusFactor);
    }

    @Override
    public void vanish() {
        Location at = this.servant.body().getLocation();
        at.getWorld().playSound(at, "minecraft:entity.enderman.teleport", SoundCategory.HOSTILE, 1.5f, 0.5f);
        at.getWorld().spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 2, 0), 60, 0.8, 1.5, 0.8, 0.08);
        remove();
    }

    @Override
    public void remove() {
        if (this.servant.body().isValid() && !this.servant.body().isDead()) this.servants.remove(this.servant);
    }

    @Override
    public String currentAttack() {
        return this.servant.ability().displayName();
    }

    @Override
    public List<String> attackNames() {
        List<String> l = new ArrayList<>();
        for (Servant.Ability a : Servant.Ability.values()) l.add(a.name().toLowerCase(Locale.ROOT));
        return l;
    }

    @Override
    public boolean forceAttack(String name) {
        try {
            return this.servant.forceAbility(Servant.Ability.valueOf(name.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}

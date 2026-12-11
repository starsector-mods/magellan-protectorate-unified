package data.scripts.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.OnHitEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.impl.combat.DisintegratorEffect;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import org.lwjgl.util.vector.Vector2f;

public class magellan_RendfireOnHit
implements OnHitEffectPlugin {
    private static final Color BOOM_COLOR = new Color(255, 225, 125, 155);
    private static final Color SMOKE_COLOR = new Color(100, 100, 100, 200);
    private static final float NEBULA_SIZE_MULT = 21.0f;
    private static final float NEBULA_RAMPUP = 0.3f;
    private static final float FX_DUR = 1.2f;
    private static final String SFX = "magellan_bonecrusher_crit";

    public void onHit(DamagingProjectileAPI projectile, CombatEntityAPI target, Vector2f point, boolean shieldHit, ApplyDamageResultAPI damageResult, CombatEngineAPI engine) {
        if (target == null || point == null || projectile == null || engine == null) {
            return;
        }
        if (!shieldHit && !projectile.isFading() && target instanceof ShipAPI) {
            Vector2f loc_target = new Vector2f(target.getLocation());
            Vector2f v_target = new Vector2f(target.getVelocity());
            Vector2f v_proj = projectile.getVelocity() != null ? new Vector2f(projectile.getVelocity()) : new Vector2f();
            Vector2f v_comp = (Vector2f)Vector2f.sub(v_proj, v_target, new Vector2f()).scale(0.03f);

            float explosion_damage;
            float explosion_size;
            float selector = 1.0f * (float)Math.random();
            if (selector <= 0.333f) {
                explosion_damage = projectile.getDamageAmount() * 0.15f;
                explosion_size = 10.0f * (0.75f + (float)Math.random() * 0.5f);
            } else {
                explosion_damage = projectile.getDamageAmount() * 0.30f;
                explosion_size = 15.0f * (0.75f + (float)Math.random() * 0.5f);
            }

            dealArmorDamage(projectile, (ShipAPI)target, point, explosion_damage);

            engine.addNebulaSmokeParticle(point, v_comp, explosion_size, NEBULA_SIZE_MULT, NEBULA_RAMPUP, 0.3f, FX_DUR, SMOKE_COLOR);
            engine.addNebulaSmokeParticle(point, v_comp, explosion_size, NEBULA_SIZE_MULT, NEBULA_RAMPUP, 0.6f, FX_DUR, SMOKE_COLOR);
            engine.spawnExplosion(point, v_comp, BOOM_COLOR, explosion_size * 8.0f, 0.3f);
            Global.getSoundPlayer().playSound(SFX, 1.0f, 1.0f, loc_target, v_comp);
        }
    }

    public static void dealArmorDamage(DamagingProjectileAPI projectile, ShipAPI target, Vector2f point, float armorDamage) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || target == null || point == null) {
            return;
        }
        ArmorGridAPI grid = target.getArmorGrid();
        if (grid == null) {
            return;
        }
        int[] cell = grid.getCellAtLocation(point);
        if (cell == null) {
            return;
        }
        int gridWidth = grid.getGrid().length;
        int gridHeight = grid.getGrid()[0].length;
        float damageTypeMult = 1.0f;
        if (projectile != null && projectile.getSource() instanceof ShipAPI) {
            damageTypeMult = DisintegratorEffect.getDamageTypeMult((ShipAPI)projectile.getSource(), target);
        }
        float damageDealt = 0.0f;
        for (int i = -2; i <= 2; ++i) {
            for (int j = -2; j <= 2; ++j) {
                if (!(i != 2 && i != -2 || j != 2 && j != -2)) continue;
                int cx = cell[0] + i;
                int cy = cell[1] + j;
                if (cx < 0 || cx >= gridWidth || cy < 0 || cy >= gridHeight) continue;
                float damMult = i == 0 && j == 0 ? 0.06666667f : (i <= 1 && i >= -1 && j <= 1 && j >= -1 ? 0.06666667f : 0.033333335f);
                float armorInCell = grid.getArmorValue(cx, cy);
                float damage = armorDamage * damMult * damageTypeMult;
                if (!((damage = Math.min(damage, armorInCell)) > 0.0f)) continue;
                target.getArmorGrid().setArmorValue(cx, cy, Math.max(0.0f, armorInCell - damage));
                damageDealt += damage;
            }
        }
        if (damageDealt > 0.0f) {
            if (projectile != null && projectile.getSource() instanceof ShipAPI && Misc.shouldShowDamageFloaty((ShipAPI)projectile.getSource(), target)) {
                engine.addFloatingDamageText(point, damageDealt, Misc.FLOATY_ARMOR_DAMAGE_COLOR, target, projectile.getSource());
            }
            target.syncWithArmorGridState();
        }
    }
}

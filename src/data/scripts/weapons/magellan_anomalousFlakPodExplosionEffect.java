package data.scripts.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

// written by CrashToDesktop

public class magellan_anomalousFlakPodExplosionEffect implements ProximityExplosionEffect {
    private static final float CORE_WIDTH_MULT = 0.67f;

    public void onExplosion(DamagingProjectileAPI explosion, DamagingProjectileAPI projectile) {
        if (projectile == null) return;
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) return;
        Vector2f from = projectile.getLocation();
        if (from == null) return;
        String specId = projectile.getProjectileSpecId();
        if (specId == null) return;

        List<CombatEntityAPI> validTargets = new ArrayList<CombatEntityAPI>();

        int owner = projectile.getOwner();

        final Color CORE_COLOR = new Color (167,167,255,255);
        final Color FRINGE_COLOR = new Color (95,141,238,255);

        int arcNum;
        float maxArcRange;
        float dam;
        float emp;
        float thickness;

        if (specId.contains("boss")) {
            arcNum = 2;
            maxArcRange = 250f;
            dam = 75f;
            emp = 50f;
            thickness = 20f;
        } else {
            arcNum = 1;
            maxArcRange = 200f;
            dam = 50f;
            emp = 34f;
            thickness = 15f;
        }

        for (CombatEntityAPI other : CombatUtils.getEntitiesWithinRange(from, maxArcRange)) {
            if (other == null) continue;
            if (!(other instanceof MissileAPI) && !(other instanceof ShipAPI)) continue;
            if (other.getOwner() == owner) continue;

            if (other instanceof ShipAPI) {
                ShipAPI otherShip = (ShipAPI) other;
                if (otherShip.isHulk()) continue;
                if (otherShip.isPhased()) continue;
            }
            if (other.getCollisionClass() == CollisionClass.NONE) continue;

            float radius = Misc.getTargetingRadius(from, other, false);
            float dist = Misc.getDistance(from, other.getLocation()) - radius;
            if (dist > maxArcRange) continue;

            validTargets.add(other);
        }

        CombatEntityAPI target = null;
        for (int i = 0; i < arcNum; i++) {
            if (!(validTargets.isEmpty())) {
                target = validTargets.get(MathUtils.getRandomNumberInRange(0, validTargets.size() - 1));
                engine.spawnEmpArc(projectile.getSource(), from, projectile, target,
                        projectile.getDamageType(),
                        dam,
                        emp,
                        100000f,
                        "realitydisruptor_emp_impact",
                        thickness,
                        FRINGE_COLOR,
                        CORE_COLOR);
            } else {
                Vector2f arcFrom = pickNoTargetDest(projectile, maxArcRange);
                Vector2f arcTo = pickNoTargetDest(projectile, maxArcRange);

                EmpArcEntityAPI arc = engine.spawnEmpArcVisual(arcFrom, null, arcTo, null, thickness, FRINGE_COLOR, CORE_COLOR);
                if (arc != null) {
                    arc.setCoreWidthOverride(thickness * CORE_WIDTH_MULT);
                }
                if (Global.getSoundPlayer() != null) {
                    Global.getSoundPlayer().playSound("realitydisruptor_emp_impact", 1f, 1f, arcTo, new Vector2f());
                }
            }
        }
    }

    // below is mostly a copy of pickNoTargetDest within the vanilla RealityDisruptorChargeGlow script

    public Vector2f pickNoTargetDest(DamagingProjectileAPI projectile, float maxArcRange) {
        float range = maxArcRange * 0.34f;
        Vector2f from = projectile.getLocation();
        Vector2f dir = Misc.getUnitVectorAtDegreeAngle((float) Math.random() * 360f);
        dir.scale(range);
        Vector2f.add(from, dir, dir);
        dir = Misc.getPointWithinRadius(dir, range * 0.25f);
        return dir;
    }
}

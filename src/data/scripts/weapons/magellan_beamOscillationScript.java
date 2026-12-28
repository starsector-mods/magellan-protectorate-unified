package data.scripts.weapons;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.Misc;
import java.util.HashMap;
import java.util.Map;
import org.lazywizard.lazylib.FastTrig;
import org.lwjgl.util.vector.Vector2f;

public class magellan_beamOscillationScript implements EveryFrameWeaponEffectPlugin {
    private float counter = 0.0f;
    private boolean runOnce = true;
    private float fcTimer = 0.1f;
    private boolean forceHoldFire = false;
    private final Map<Integer, BeamAPI> beamMap = new HashMap<>();
    private final Map<Integer, Float> oscillationWidthMap = new HashMap<>();

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (engine == null || engine.isPaused() || weapon == null) {
            return;
        }

        // Fire-control discipline for AI-controlled Ramey-Beta spinal lance only (never block manual player fire)
        ShipAPI ship = weapon.getShip();
        if (ship != null && ship != engine.getPlayerShip() && ship.getShipAI() != null
                && ship.getHullSpec() != null && ship.getHullSpec().getHullId() != null
                && ship.getHullSpec().getHullId().startsWith("magellan_lev_lancefrig")) {
            fcTimer += amount;
            if (fcTimer >= 0.1f) {
                fcTimer = 0f;
                float closestEnemyDist = getClosestEnemyInArc(engine, weapon, ship);
                forceHoldFire = (closestEnemyDist < 0f) || isFriendlyInLineOfFire(engine, weapon, ship, closestEnemyDist);
            }
            if (forceHoldFire) {
                weapon.setForceNoFireOneFrame(true);
            }
        }

        if (weapon.getChargeLevel() <= 0.0f) {
            this.counter = 0.0f;
            this.beamMap.clear();
            this.oscillationWidthMap.clear();
            this.runOnce = true;
            return;
        }
        if (this.runOnce) {
            int idx = 0;
            for (BeamAPI beam : engine.getBeams()) {
                if (beam.getWeapon() != weapon || this.beamMap.containsValue(beam)) continue;
                this.beamMap.put(idx++, beam);
            }
            if (!this.beamMap.isEmpty()) {
                this.runOnce = false;
            }
        }
        this.counter += amount;
        for (Map.Entry<Integer, BeamAPI> entry : this.beamMap.entrySet()) {
            Integer i = entry.getKey();
            BeamAPI beam2 = entry.getValue();
            if (beam2 == null) continue;
            Float baseWidth = this.oscillationWidthMap.get(i);
            if (baseWidth == null) {
                baseWidth = beam2.getWidth();
                this.oscillationWidthMap.put(i, baseWidth);
            }
            float radCountPrim = this.counter * 2.0f * (float) Math.PI / 0.12f;
            float radCountSec = this.counter * 2.0f * (float) Math.PI / 0.3f;
            float oscillationPhasePrim = (float) FastTrig.sin(radCountPrim) * 0.4f + 0.6f;
            float oscillationPhaseSec = (float) FastTrig.sin(radCountSec) * 0.2f + 0.8f;
            beam2.setWidth(baseWidth * oscillationPhasePrim * oscillationPhaseSec);
        }
    }

    private float getClosestEnemyInArc(CombatEngineAPI engine, WeaponAPI weapon, ShipAPI ship) {
        if (engine == null || engine.getShips() == null) return -1f;

        Vector2f weaponLoc = weapon.getLocation();
        float weaponAngle = weapon.getCurrAngle();
        float halfCone = Math.min(10.0f, Math.max(2.5f, weapon.getArc() * 0.5f));
        float closestDist = Float.MAX_VALUE;

        for (ShipAPI enemy : engine.getShips()) {
            if (enemy == null || !enemy.isAlive() || enemy.isHulk() || enemy.getOwner() == ship.getOwner()
                    || enemy.isShuttlePod() || enemy.isPhased()) continue;

            float effectiveRadius = (enemy.getShield() != null && enemy.getShield().isOn())
                    ? Math.max(enemy.getCollisionRadius(), enemy.getShieldRadiusEvenIfNoShield())
                    : enemy.getCollisionRadius();
            float dist = Misc.getDistance(weaponLoc, enemy.getLocation());
            if (dist > weapon.getRange() + effectiveRadius) continue;

            float angleToEnemy = calcAngleInDegrees(weaponLoc, enemy.getLocation());
            float diff = calcAngleDiff(weaponAngle, angleToEnemy);
            float angularRadius = (float) Math.toDegrees(Math.atan2(effectiveRadius, Math.max(10f, dist)));
            if (diff <= (halfCone + angularRadius) && dist < closestDist) {
                closestDist = dist;
            }
        }

        return closestDist == Float.MAX_VALUE ? -1f : closestDist;
    }

    private boolean isFriendlyInLineOfFire(CombatEngineAPI engine, WeaponAPI weapon, ShipAPI ship, float maxCheckDist) {
        if (engine == null || engine.getShips() == null) return false;

        Vector2f weaponLoc = weapon.getLocation();
        float weaponAngle = weapon.getCurrAngle();
        float halfCone = Math.min(10.0f, Math.max(2.5f, weapon.getArc() * 0.5f));

        for (ShipAPI friendly : engine.getShips()) {
            if (friendly == null || friendly == ship || !friendly.isAlive() || friendly.isHulk() || friendly.isPhased()) continue;
            if (friendly.getOwner() != ship.getOwner() || friendly.isFighter() || friendly.isDrone()) continue;

            float dist = Misc.getDistance(weaponLoc, friendly.getLocation());
            if (dist >= maxCheckDist || dist > weapon.getRange() + friendly.getCollisionRadius()) continue;

            float effectiveRadius = (friendly.getShield() != null && friendly.getShield().isOn())
                    ? Math.max(friendly.getCollisionRadius(), friendly.getShieldRadiusEvenIfNoShield())
                    : friendly.getCollisionRadius();

            float angleToFriendly = calcAngleInDegrees(weaponLoc, friendly.getLocation());
            float diff = calcAngleDiff(weaponAngle, angleToFriendly);
            float angularRadius = (float) Math.toDegrees(Math.atan2(effectiveRadius + 35f, Math.max(10f, dist)));
            if (diff <= (halfCone + angularRadius)) {
                return true;
            }
        }
        return false;
    }

    private static float calcAngleInDegrees(Vector2f from, Vector2f to) {
        if (from == null || to == null) return 0f;
        return (float) Math.toDegrees(Math.atan2(to.y - from.y, to.x - from.x));
    }

    private static float calcAngleDiff(float a1, float a2) {
        float diff = Math.abs(a1 - a2) % 360f;
        if (diff > 180f) {
            diff = 360f - diff;
        }
        return diff;
    }
}

package data.shipsystems.ai;

import com.fs.starfarer.api.combat.CombatAssignmentType;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI.AssignmentInfo;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAIScript;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import data.shipsystems.magellan_anomalousOverdriveStats;
import org.lwjgl.util.vector.Vector2f;

/**
 * Throttled AI for the Duncan-class Anomalous Overdrive system.
 * Uses actual range bonus (+25% / +35% boss) and avoids popping the
 * maneuverability-debuff system while retreating or dodging.
 */
public class magellan_anomalousOverdriveAI implements ShipSystemAIScript {
    private static final float HYSTERESIS_TIME_ACTIVE = 2.0f;
    private static final float HYSTERESIS_TIME = 3.0f;

    private CombatEngineAPI engine;
    private ShipwideAIFlags flags;
    private ShipAPI ship;
    private ShipSystemAPI system;
    private float maxDesire = 0f;
    private final IntervalUtil tracker = new IntervalUtil(0.2f, 0.35f);

    @Override
    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.flags = flags;
        this.system = system;
        this.engine = engine;
        this.maxDesire = 0f;
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        if (engine == null || engine.isPaused() || ship == null || !ship.isAlive() || ship.isHulk()
                || system == null || flags == null) {
            return;
        }
        if (ship.getFluxTracker() != null && ship.getFluxTracker().isOverloadedOrVenting()) {
            return;
        }

        tracker.advance(amount);
        if (!tracker.intervalElapsed()) {
            return;
        }

        if (!magellan_anomalousOverdriveStats.isUsable(ship, system)) {
            return;
        }

        boolean boss = magellan_anomalousOverdriveStats.isBoss(ship);
        float gauge = magellan_anomalousOverdriveStats.getGauge(ship);
        float drainTime = boss
                ? magellan_anomalousOverdriveStats.BOSS_GAUGE_DRAIN_TIME
                : magellan_anomalousOverdriveStats.GAUGE_DRAIN_TIME;
        float gaugeTimeLeft = gauge * drainTime;
        boolean overloadDanger = gaugeTimeLeft < 1.0f;

        boolean lowGauge = system.isActive() ? gauge < 0.25f : gauge < 0.55f;
        boolean highGauge = system.isActive() ? gauge >= 0.50f : gauge >= 0.75f;

        float fluxLevel = ship.getFluxLevel();
        float hardFluxLevel = ship.getHardFluxLevel();
        boolean highFlux = fluxLevel >= 0.70f || hardFluxLevel >= 0.50f;
        boolean criticalFlux = fluxLevel >= 0.88f || hardFluxLevel >= 0.75f;
        boolean panic = ship.getHullLevel() <= 0.33f || ship.getCurrentCR() <= 0.20f;

        float baseRange = 1000f;
        boolean firingBuiltInLance = false;
        if (ship.getUsableWeapons() != null) {
            for (WeaponAPI weapon : ship.getUsableWeapons()) {
                if (weapon == null || weapon.getType() == WeaponType.MISSILE) continue;
                if (weapon.getRange() > baseRange) {
                    baseRange = weapon.getRange();
                }
                if (system.isActive() && weapon.isFiring()
                        && weapon.getId() != null && weapon.getId().contains("heavylance_builtin")) {
                    firingBuiltInLance = true;
                }
            }
        }

        // Actual active range bonus: +25% standard / +35% boss
        float activeRangeMult = boss
                ? (1f + magellan_anomalousOverdriveStats.BOSS_ACTIVE_RANGE_BONUS * 0.01f)
                : (1f + magellan_anomalousOverdriveStats.ACTIVE_RANGE_BONUS * 0.01f);

        CombatEntityAPI immediateTarget = null;
        if (flags.getCustom(AIFlags.MANEUVER_TARGET) instanceof CombatEntityAPI) {
            immediateTarget = (CombatEntityAPI) flags.getCustom(AIFlags.MANEUVER_TARGET);
        } else if (target != null) {
            immediateTarget = target;
        } else {
            immediateTarget = ship.getShipTarget();
        }

        boolean validTarget = immediateTarget != null && immediateTarget.getOwner() != ship.getOwner();
        if (immediateTarget instanceof ShipAPI) {
            ShipAPI tShip = (ShipAPI) immediateTarget;
            validTarget = validTarget && tShip.isAlive() && !tShip.isHulk() && !tShip.isPhased();
        }

        boolean inBoostedRange = false;
        if (validTarget) {
            float effectiveRange = baseRange * activeRangeMult + ship.getCollisionRadius() + immediateTarget.getCollisionRadius();
            float dist = Misc.getDistance(ship.getLocation(), immediateTarget.getLocation());
            inBoostedRange = dist <= effectiveRange;
        }

        AssignmentInfo assignment = null;
        if (engine.getFleetManager(ship.getOwner()) != null
                && engine.getFleetManager(ship.getOwner()).getTaskManager(ship.isAlly()) != null) {
            assignment = engine.getFleetManager(ship.getOwner()).getTaskManager(ship.isAlly()).getAssignmentFor(ship);
        }

        // Do NOT engage a maneuverability-debuff system when fleeing or turning hard
        boolean retreating = flags.hasFlag(AIFlags.RUN_QUICKLY)
                || flags.hasFlag(AIFlags.BACKING_OFF)
                || (assignment != null && assignment.getType() == CombatAssignmentType.RETREAT);
        if (retreating) {
            if (system.isActive()) {
                ship.useSystem();
            }
            maxDesire = 0f;
            return;
        }

        float desire = 0f;

        if (inBoostedRange) {
            desire += criticalFlux ? 0.25f : (highFlux ? 0.65f : 1.0f);
        }

        if (firingBuiltInLance) {
            desire += 0.55f;
        }

        if (flags.hasFlag(AIFlags.DO_NOT_BACK_OFF) || flags.hasFlag(AIFlags.DO_NOT_PURSUE)) {
            desire += highGauge ? 0.35f : 0.15f;
        }

        if (flags.hasFlag(AIFlags.SAFE_VENT) && !inBoostedRange) {
            desire -= 0.75f;
        }

        if (flags.hasFlag(AIFlags.TURN_QUICKLY) && !system.isActive()) {
            desire -= 0.6f;
        }

        if (panic && inBoostedRange && !overloadDanger) {
            desire += 0.6f;
        }

        if (lowGauge && !panic) {
            desire *= 0.6f;
        }

        if (overloadDanger && !panic) {
            desire = 0f;
        }

        float step = tracker.getMaxInterval();
        if (desire > maxDesire) {
            maxDesire = desire;
        } else {
            float decayTime = system.isActive() ? HYSTERESIS_TIME_ACTIVE : HYSTERESIS_TIME;
            maxDesire -= Math.min(1f, step / decayTime) * (maxDesire - desire);
        }

        float targetDesire = system.isActive() ? 0.45f : 0.75f;
        if (system.isActive()) {
            if (maxDesire < targetDesire || (overloadDanger && !panic)) {
                ship.useSystem();
            }
        } else {
            if (maxDesire >= targetDesire && !overloadDanger) {
                ship.useSystem();
            }
        }
    }
}

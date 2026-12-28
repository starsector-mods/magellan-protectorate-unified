package data.scripts.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import data.shipsystems.RameyDroneTeleportStats;

import java.awt.Color;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import com.fs.starfarer.api.input.InputEventAPI;

public class magellan_TargetingBeamEffect implements BeamEffectPlugin, EveryFrameWeaponEffectPlugin {

    public static final String BUFF_ID = "magellan_targeting_laser_buff";
    public static final String DEBUFF_ID = "magellan_targeting_laser_debuff";
    public static final float DAMAGE_BUFF_PERCENT = 5.0f;
    public static final float FLUX_REDUCTION_PERCENT = -5.0f;

    // Track actively painted targets and active target contact per source ship
    private static final String CLEANUP_PLUGIN_KEY = "magellan_targeting_beam_cleanup_plugin";
    private static final Map<ShipAPI, Map<ShipAPI, Float>> PAINTED_TARGETS = new WeakHashMap<>();
    private static final Map<ShipAPI, Float> SOURCE_BUFF_DURATIONS = new WeakHashMap<>();
    private static final Map<ShipAPI, Float> LAST_TICK_TIME = new WeakHashMap<>();
    private static final Map<ShipAPI, List<ShipAPI>> BUFFED_DRONES = new WeakHashMap<>();
    private static WeakReference<CombatEngineAPI> lastEngineRef = null;

    private static void resetIfNewEngine(CombatEngineAPI engine) {
        if (engine == null) return;
        CombatEngineAPI last = lastEngineRef != null ? lastEngineRef.get() : null;
        if (last != engine) {
            PAINTED_TARGETS.clear();
            SOURCE_BUFF_DURATIONS.clear();
            LAST_TICK_TIME.clear();
            BUFFED_DRONES.clear();
            lastEngineRef = new WeakReference<>(engine);
        }
    }

    private static boolean isPaintedByAnyAliveSource(ShipAPI target) {
        if (target == null) return false;
        CombatEngineAPI eng = Global.getCombatEngine();
        for (Map.Entry<ShipAPI, Map<ShipAPI, Float>> entry : PAINTED_TARGETS.entrySet()) {
            ShipAPI src = entry.getKey();
            if (entry.getValue().containsKey(target) && src != null && src.isAlive() && !src.isHulk()
                    && (eng == null || eng.isEntityInPlay(src))) {
                Float d = entry.getValue().get(target);
                if (d != null && d > 0f) {
                    return true;
                }
            }
        }
        return false;
    }

    private void ensureCleanupPlugin(CombatEngineAPI engine) {
        if (engine == null || engine.getCustomData() == null) return;
        if (engine.getCustomData().containsKey(CLEANUP_PLUGIN_KEY)) return;
        engine.getCustomData().put(CLEANUP_PLUGIN_KEY, Boolean.TRUE);
        engine.addPlugin(new BaseEveryFrameCombatPlugin() {
            @Override
            public void advance(float amount, List<InputEventAPI> events) {
                CombatEngineAPI eng = Global.getCombatEngine();
                if (eng == null || eng.isPaused()) return;
                if (PAINTED_TARGETS.isEmpty() && SOURCE_BUFF_DURATIONS.isEmpty()) return;
                List<ShipAPI> deadSources = new ArrayList<>();
                for (ShipAPI src : PAINTED_TARGETS.keySet()) {
                    if (src == null || !src.isAlive() || src.isHulk() || !eng.isEntityInPlay(src)) {
                        deadSources.add(src);
                    }
                }
                for (ShipAPI src : SOURCE_BUFF_DURATIONS.keySet()) {
                    if ((src == null || !src.isAlive() || src.isHulk() || !eng.isEntityInPlay(src)) && !deadSources.contains(src)) {
                        deadSources.add(src);
                    }
                }
                for (ShipAPI dead : deadSources) {
                    SOURCE_BUFF_DURATIONS.remove(dead);
                    LAST_TICK_TIME.remove(dead);
                    Map<ShipAPI, Float> targets = PAINTED_TARGETS.remove(dead);
                    if (targets != null) for (ShipAPI target : targets.keySet()) {
                        if (!isPaintedByAnyAliveSource(target)) removeTargetDebuff(target);
                    }
                    if (dead != null) {
                        removeSourceBuff(dead);
                    }
                }
            }
        });
    }

    public static ShipAPI getPaintedTarget(ShipAPI source) {
        if (source == null) return null;
        resetIfNewEngine(Global.getCombatEngine());
        Map<ShipAPI, Float> targets = PAINTED_TARGETS.get(source);
        ShipAPI result = null;
        if (targets != null) for (Map.Entry<ShipAPI, Float> entry : targets.entrySet()) {
            ShipAPI t = entry.getKey();
            if (t != null && t.isAlive() && !t.isHulk() && entry.getValue() > 0f) result = t;
        }
        return result;
    }

    public static boolean isSourceBuffActive(ShipAPI source) {
        if (source == null) return false;
        resetIfNewEngine(Global.getCombatEngine());
        Float dur = SOURCE_BUFF_DURATIONS.get(source);
        return dur != null && dur > 0f;
    }

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (engine == null || engine.isPaused() || weapon == null) return;
        resetIfNewEngine(engine);

        ShipAPI ship = weapon.getShip();
        if (ship == null) return;

        // Guard against multiple targeting lasers on the same ship decrementing shared timers multiple times per frame
        float now = engine.getTotalElapsedTime(false);
        Float lastTick = LAST_TICK_TIME.get(ship);
        if (lastTick != null && now > 0f && Float.compare(lastTick, now) == 0) {
            return;
        }
        if (now > 0f) {
            LAST_TICK_TIME.put(ship, now);
        }

        // Update painted duration timer
        Map<ShipAPI, Float> targets = PAINTED_TARGETS.get(ship);
        if (targets != null) {
            List<ShipAPI> expired = new ArrayList<>();
            for (Map.Entry<ShipAPI, Float> entry : targets.entrySet()) {
                float remaining = entry.getValue() - amount;
                if (remaining <= 0f) expired.add(entry.getKey());
                else entry.setValue(remaining);
            }
            for (ShipAPI target : expired) targets.remove(target);
            if (targets.isEmpty()) PAINTED_TARGETS.remove(ship);
            for (ShipAPI target : expired) if (!isPaintedByAnyAliveSource(target)) removeTargetDebuff(target);
        }

        // Update source buff duration timer - only active while laser is in contact with enemy shield or hull
        Float buffDur = SOURCE_BUFF_DURATIONS.get(ship);
        if (buffDur != null) {
            buffDur -= amount;
            if (buffDur <= 0f) {
                SOURCE_BUFF_DURATIONS.remove(ship);
                removeSourceBuff(ship);
            } else {
                SOURCE_BUFF_DURATIONS.put(ship, buffDur);
            }
        } else if (BUFFED_DRONES.containsKey(ship)) {
            removeSourceBuff(ship);
        }
    }

    @Override
    public void advance(float amount, CombatEngineAPI engine, BeamAPI beam) {
        if (engine == null || engine.isPaused() || beam == null) return;
        resetIfNewEngine(engine);

        ShipAPI source = beam.getSource();
        CombatEntityAPI targetEntity = beam.getDamageTarget();

        // Contact with enemy shield or hull required to paint target and activate buff
        if (source != null && targetEntity instanceof ShipAPI && beam.getBrightness() > 0.1f) {
            ShipAPI targetShip = (ShipAPI) targetEntity;
            if (targetShip.isAlive() && targetShip.getOwner() != source.getOwner()) {
                ensureCleanupPlugin(engine);
                Map<ShipAPI, Float> targets = PAINTED_TARGETS.computeIfAbsent(source, key -> new LinkedHashMap<>());
                targets.remove(targetShip);
                targets.put(targetShip, 0.25f);
                SOURCE_BUFF_DURATIONS.put(source, 0.25f);
                applySourceBuff(source);
                applyTargetDebuff(targetShip);

                if (Math.random() < 0.25) {
                    engine.addHitParticle(
                        beam.getTo(),
                        targetShip.getVelocity(),
                        Math.min(15f, targetShip.getCollisionRadius() * 0.1f + 5f),
                        0.8f,
                        0.15f,
                        new Color(255, 60, 60, 200)
                    );
                }
            }
        }
    }

    private void applySourceBuff(ShipAPI ship) {
        if (ship == null || ship.getMutableStats() == null) return;
        // Buff source ship: -5% weapon flux cost (+5% damage comes solely from painted target's incoming-damage debuff)
        ship.getMutableStats().getEnergyWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);
        ship.getMutableStats().getBallisticWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);
        ship.getMutableStats().getMissileWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);

        // Buff slaved drones: -5% weapon flux cost
        List<ShipAPI> previousDrones = BUFFED_DRONES.get(ship);
        List<ShipAPI> drones = RameyDroneTeleportStats.getActiveDrones(ship);
        List<ShipAPI> tracked = new ArrayList<>();
        for (ShipAPI drone : drones) {
            if (drone != null && drone.isAlive() && drone.getMutableStats() != null) {
                tracked.add(drone);
                drone.getMutableStats().getEnergyWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);
                drone.getMutableStats().getBallisticWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);
                drone.getMutableStats().getMissileWeaponFluxCostMod().modifyPercent(BUFF_ID, FLUX_REDUCTION_PERCENT);
            }
        }
        if (previousDrones != null) {
            for (ShipAPI prev : previousDrones) {
                if (prev != null && !tracked.contains(prev)) {
                    unmodifyDroneStats(prev);
                }
            }
        }
        BUFFED_DRONES.put(ship, tracked);

        if (Global.getCombatEngine() != null && ship == Global.getCombatEngine().getPlayerShip()) {
            Global.getCombatEngine().maintainStatusForPlayerShip(
                BUFF_ID,
                "graphics/Magellan/icons/hullsys/magellan_fighter.png",
                "Targeting Laser Active",
                "-5% Flux Cost (target +5% dmg taken)",
                false
            );
        }
    }

    private void unmodifyDroneStats(ShipAPI drone) {
        if (drone != null && drone.getMutableStats() != null) {
            drone.getMutableStats().getEnergyWeaponFluxCostMod().unmodify(BUFF_ID);
            drone.getMutableStats().getBallisticWeaponFluxCostMod().unmodify(BUFF_ID);
            drone.getMutableStats().getMissileWeaponFluxCostMod().unmodify(BUFF_ID);
        }
    }

    private void removeSourceBuff(ShipAPI ship) {
        if (ship == null) return;
        if (ship.getMutableStats() != null) {
            ship.getMutableStats().getEnergyWeaponFluxCostMod().unmodify(BUFF_ID);
            ship.getMutableStats().getBallisticWeaponFluxCostMod().unmodify(BUFF_ID);
            ship.getMutableStats().getMissileWeaponFluxCostMod().unmodify(BUFF_ID);
        }

        List<ShipAPI> drones = RameyDroneTeleportStats.getActiveDrones(ship);
        List<ShipAPI> previouslyBuffed = BUFFED_DRONES.remove(ship);
        List<ShipAPI> allDrones = new ArrayList<>(drones);
        if (previouslyBuffed != null) {
            for (ShipAPI d : previouslyBuffed) {
                if (d != null && !allDrones.contains(d)) {
                    allDrones.add(d);
                }
            }
        }
        for (ShipAPI drone : allDrones) {
            unmodifyDroneStats(drone);
        }
    }

    private void applyTargetDebuff(ShipAPI target) {
        if (target == null || target.getMutableStats() == null) return;
        target.getMutableStats().getHullDamageTakenMult().modifyPercent(DEBUFF_ID, DAMAGE_BUFF_PERCENT);
        target.getMutableStats().getArmorDamageTakenMult().modifyPercent(DEBUFF_ID, DAMAGE_BUFF_PERCENT);
        target.getMutableStats().getShieldDamageTakenMult().modifyPercent(DEBUFF_ID, DAMAGE_BUFF_PERCENT);
        target.getMutableStats().getEmpDamageTakenMult().modifyPercent(DEBUFF_ID, DAMAGE_BUFF_PERCENT);

        if (Global.getCombatEngine() != null && target == Global.getCombatEngine().getPlayerShip()) {
            Global.getCombatEngine().maintainStatusForPlayerShip(
                DEBUFF_ID,
                "graphics/Magellan/icons/hullsys/magellan_fighter.png",
                "Laser Illuminated",
                "Incoming Damage +5%",
                true
            );
        }
    }

    private void removeTargetDebuff(ShipAPI target) {
        if (target == null || target.getMutableStats() == null) return;
        target.getMutableStats().getHullDamageTakenMult().unmodify(DEBUFF_ID);
        target.getMutableStats().getArmorDamageTakenMult().unmodify(DEBUFF_ID);
        target.getMutableStats().getShieldDamageTakenMult().unmodify(DEBUFF_ID);
        target.getMutableStats().getEmpDamageTakenMult().unmodify(DEBUFF_ID);
    }
}

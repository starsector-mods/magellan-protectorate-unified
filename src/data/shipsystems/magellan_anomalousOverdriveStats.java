package data.shipsystems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import java.awt.Color;

import data.scripts.shenUtils;
import org.lazywizard.lazylib.CollisionUtils;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.entities.AnchoredEntity;
import org.lwjgl.util.vector.Vector2f;
import java.util.concurrent.ThreadLocalRandom;

/*
 * originally written by DarkRevenant
 * adapted by gettag, then further modified by CrashToDesktop
 */

public class magellan_anomalousOverdriveStats extends BaseShipSystemScript {

    

    //Internal timer
    

    private static final float TICK_TIME = 0.015f;
    private static final Map<HullSize, Float> EXTEND_TIME = new HashMap<>();
    private static final Map<HullSize, Float> BASE_SPARK_CHANCE_PER_TICK = new HashMap<>();
    private static final Map<HullSize, Integer> SPARKS_ON_OVERLOAD = new HashMap<>();

    static {
        EXTEND_TIME.put(HullSize.DEFAULT, 0.1f);
        EXTEND_TIME.put(HullSize.FIGHTER, 0.75f);
        EXTEND_TIME.put(HullSize.FRIGATE, 0.1f);
        EXTEND_TIME.put(HullSize.DESTROYER, 0.125f);
        EXTEND_TIME.put(HullSize.CRUISER, 0.15f);
        EXTEND_TIME.put(HullSize.CAPITAL_SHIP, 0.175f);

        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.DEFAULT, TICK_TIME * 3f);
        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.FIGHTER, TICK_TIME * 2.5f);
        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.FRIGATE, TICK_TIME * 3f);
        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.DESTROYER, TICK_TIME * 3.5f);
        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.CRUISER, TICK_TIME * 4f);
        BASE_SPARK_CHANCE_PER_TICK.put(HullSize.CAPITAL_SHIP, TICK_TIME * 4.5f);

        SPARKS_ON_OVERLOAD.put(HullSize.DEFAULT, 4);
        SPARKS_ON_OVERLOAD.put(HullSize.FIGHTER, 2);
        SPARKS_ON_OVERLOAD.put(HullSize.FRIGATE, 4);
        SPARKS_ON_OVERLOAD.put(HullSize.DESTROYER, 6);
        SPARKS_ON_OVERLOAD.put(HullSize.CRUISER, 8);
        SPARKS_ON_OVERLOAD.put(HullSize.CAPITAL_SHIP, 10);
    }

    /**
     * base overdrive effects
     */
    public static final float GAUGE_DRAIN_TIME = 15f;
    public static final float GAUGE_REGEN_TIME = 30f;
    public static final float BOSS_GAUGE_DRAIN_TIME = 20f;
    public static final float BOSS_GAUGE_REGEN_TIME = 25f;

    public static final float CR_LOSS_MULT = 3f;
    public static final float BOSS_CR_LOSS_MULT = 1f;

    public static final float COOLDOWN_MIN = 0.25f;
    public static final float COOLDOWN_MAX = 1f;
    public static final float OVERLOAD_DUR = 10f;
    public static final float OVER_GAUGE_LEVEL = 0.5f;
    public static final float MAX_OVERLEVEL = 3f;

    /**
     * system effects
     */
    public static final float PASSIVE_RANGE_BONUS = 10f;
    public static final float BOSS_PASSIVE_RANGE_BONUS = 15f;
    public static final float ACTIVE_RANGE_BONUS = 25f;
    public static final float BOSS_ACTIVE_RANGE_BONUS = 35f;
    public static final float PD_MINUS = 40f;

    public static final float PROJ_SPEED_BONUS = 20f;
    public static final float TURN_BONUS = 75f;
    public static final float ENERGY_DMG_BONUS = 15f;
    public static final float BALLISTIC_ROF = 15f;

    public static final float SPEED_MALUS = -50f;
    public static final float SPEED_BONUS = 40f;
    public static final float BOSS_SPEED_MALUS = -25f;
    public static final float BOSS_SPEED_BONUS = 40f;

    public static final float MANEUVERABILITY_MALUS = -50f;
    public static final float MANEUVERABILITY_BONUS = 60f;
    public static final float BOSS_MANEUVERABILITY_MALUS = -25f;
    public static final float BOSS_MANEUVERABILITY_BONUS = 60f;

    public static final float PASSIVE_TIME_ACCELERATION = 5f;
    public static final float ACTIVE_TIME_ACCELERATION = 50f;
    public static final float BOSS_PASSIVE_TIME_ACCELERATION = 10f;
    public static final float BOSS_ACTIVE_TIME_ACCELERATION = 75f;

    private static final Color OVERLOAD_COLOR_TEXT = new Color(225, 50, 50, 155);

    private static final Color ENGINE_COLOR_RIFT = new Color(150,50,255,255);
    private static final Color CONTRAIL_COLOR_RIFT = new Color(65,60,40, 0);

    private static final Color SPARKS_BASE = new Color(231, 234, 246,155);
    private static final Color SPARKS_RIFT = new Color(50,50,255,155);

    private static final Color WEAPON_GLOW_BASE = new Color(130, 110, 110,155);
    private static final Color WEAPON_GLOW_RIFT = new Color(50,50,255,155);

    private static final Color JITTER_COLOR = new Color(53, 124, 208, 40);
    private static final Color JITTER_UNDER_COLOR = new Color(90,165,255,40);

    

    private static final Vector2f ZERO = new Vector2f();
    private static final String DATA_KEY_ID = "magellan_anomalousOverdriveStats";

    /**
     * different stats get enabled when you have the Ancient's Wrath hullmod
     * this hullmod should, under normal circumstances, never be available to the player
     */
    public static boolean isBoss(ShipAPI ship) {
        return ship != null && ship.getVariant() != null && ship.getVariant().hasHullMod("magellan_ancientWrath");
    }

    private static OverdriveData getOrCreateData(CombatEngineAPI engine, ShipAPI ship) {
        if (engine == null || engine.getCustomData() == null || ship == null) {
            return null;
        }
        String key = DATA_KEY_ID + ship.getId();
        Object data = engine.getCustomData().get(key);
        if (data instanceof OverdriveData) {
            return (OverdriveData) data;
        }
        OverdriveData odData = new OverdriveData();
        odData.gauge = 1f;
        engine.getCustomData().put(key, odData);
        return odData;
    }

    private static OverdriveData getData(ShipAPI ship) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || engine.getCustomData() == null || ship == null) {
            return null;
        }
        Object data = engine.getCustomData().get(DATA_KEY_ID + ship.getId());
        return (data instanceof OverdriveData) ? (OverdriveData) data : null;
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats == null) {
            return;
        }
        final ShipAPI ship = (stats.getEntity() instanceof ShipAPI) ? (ShipAPI) stats.getEntity() : null;
        if (ship == null || !ship.isAlive() || ship.isHulk()) {
            unapply(stats, id);
            return;
        }
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }

        final String modId = id + "_" + ship.getId();

        boolean player = ship == engine.getPlayerShip();

        OverdriveData odData = getOrCreateData(engine, ship);
        if (odData == null) {
            return;
        }

        float shipRadius = shenUtils.effectiveRadius(ship);
        float amount = engine.getElapsedInLastFrame();
        if (engine.isPaused()) {
            amount = 0f;
        }

        float gaugeDrainTime;
        float gaugeRegenTime;
        if (isBoss(ship)) {
            gaugeDrainTime = BOSS_GAUGE_DRAIN_TIME;
            gaugeRegenTime = BOSS_GAUGE_REGEN_TIME;
        } else {
            gaugeDrainTime = GAUGE_DRAIN_TIME;
            gaugeRegenTime = GAUGE_REGEN_TIME;
        }
        float overGaugeLevel = OVER_GAUGE_LEVEL;
        float maxOverlevel = MAX_OVERLEVEL;
        float sparkIntensity = 1f;
        float volumeShift = 0.8f;

        float effectLevelSquared = effectLevel * effectLevel;
        float effectOverlevel = 1f;
        if ((odData.gauge < overGaugeLevel)) {
            effectOverlevel = 1f / shenUtils.lerp(1f / maxOverlevel, 1f, Math.max(0f, odData.gauge) / overGaugeLevel);
        }
        float effectOverlevelSquared = effectOverlevel * effectOverlevel;
        float redline = Math.min(1f, Math.max(0f, (effectOverlevel - 1f) * 0.5f));

        if (ship.getFluxTracker() != null && !ship.getFluxTracker().isOverloaded()) {
            odData.shutdown = false;
        }

        float fastColorChange = (effectOverlevel * effectOverlevel - 1f) * effectLevel;
        if (fastColorChange >= 1f) {
            fastColorChange = 1f;
        }

        if (ship.getSystem() != null) {
            ship.getSystem().setCooldown(Math.max(0f, shenUtils.lerp(COOLDOWN_MAX * (float) Math.sqrt(effectOverlevel), COOLDOWN_MIN, odData.gauge)));
        }

        // static effects
        stats.getBeamPDWeaponRangeBonus().modifyPercent(modId, -PD_MINUS * effectLevel);
        stats.getNonBeamPDWeaponRangeBonus().modifyPercent(modId, -PD_MINUS * effectLevel);

        stats.getEnergyWeaponDamageMult().modifyPercent(modId, ENERGY_DMG_BONUS * effectLevel);
        stats.getBallisticRoFMult().modifyPercent(modId, BALLISTIC_ROF * effectLevel);

        /*
         * dynamic effects
         * range bonus
         */
        float passiveRange = isBoss(ship) ? BOSS_PASSIVE_RANGE_BONUS : PASSIVE_RANGE_BONUS;
        float activeRange = isBoss(ship) ? BOSS_ACTIVE_RANGE_BONUS : ACTIVE_RANGE_BONUS;
        float passiveCur = passiveRange * (0.5f + (odData.gauge * 0.5f));
        float RANGE_MULT = shenUtils.lerp(passiveCur, activeRange, effectLevel);

        stats.getBallisticWeaponRangeBonus().modifyPercent(modId, RANGE_MULT);
        stats.getEnergyWeaponRangeBonus().modifyPercent(modId, RANGE_MULT);

        // projectile speed
        stats.getBallisticProjectileSpeedMult().modifyPercent(modId, PROJ_SPEED_BONUS * effectLevel);
        stats.getEnergyProjectileSpeedMult().modifyPercent(modId, PROJ_SPEED_BONUS * effectLevel);

        // weapon turn speed
        stats.getWeaponTurnRateBonus().modifyFlat(modId, TURN_BONUS * (redline * effectLevel));
        stats.getBeamWeaponTurnRateBonus().modifyFlat(modId, TURN_BONUS * (redline * effectLevel));

        // time acceleration
        float shipTimeMult;
        if (isBoss(ship)) {
            shipTimeMult = 1f + shenUtils.lerp(BOSS_PASSIVE_TIME_ACCELERATION, BOSS_ACTIVE_TIME_ACCELERATION, (redline * effectLevel)) * 0.01f;
        } else {
            shipTimeMult = 1f + shenUtils.lerp(PASSIVE_TIME_ACCELERATION, ACTIVE_TIME_ACCELERATION, (redline * effectLevel)) * 0.01f;
        }

        stats.getTimeMult().modifyMult(modId, shipTimeMult);
        if (player) {
            engine.getTimeMult().modifyMult(modId, 1f / shipTimeMult);
        } else {
            engine.getTimeMult().unmodify(modId);
        }

        // speed & maneuverability
        float shipSpeedMult;
        float shipManeuverMult;
        if (isBoss(ship)) {
            shipSpeedMult = shenUtils.lerp(BOSS_SPEED_MALUS, BOSS_SPEED_BONUS, (redline * effectLevel));
            shipManeuverMult = shenUtils.lerp(BOSS_MANEUVERABILITY_MALUS, BOSS_MANEUVERABILITY_BONUS, (redline * effectLevel));
        } else {
            shipSpeedMult = shenUtils.lerp(SPEED_MALUS, SPEED_BONUS, (redline * effectLevel));
            shipManeuverMult = shenUtils.lerp(MANEUVERABILITY_MALUS, MANEUVERABILITY_BONUS, (redline * effectLevel));
        }

        stats.getMaxSpeed().modifyPercent(modId, shipSpeedMult);
        stats.getAcceleration().modifyPercent(modId, shipManeuverMult);
        stats.getDeceleration().modifyPercent(modId, shipManeuverMult);
        stats.getTurnAcceleration().modifyPercent(modId, shipManeuverMult);
        stats.getMaxTurnRate().modifyPercent(modId, shipManeuverMult);

        // combat readiness
        if (isBoss(ship)) {
            odData.totalPeakTimeLoss += (BOSS_CR_LOSS_MULT - 1f) * effectLevel * effectOverlevelSquared * amount;
            stats.getCRLossPerSecondPercent().modifyMult(modId, shenUtils.lerp(1f, BOSS_CR_LOSS_MULT, effectOverlevel * effectLevel));
        } else {
            odData.totalPeakTimeLoss += (CR_LOSS_MULT - 1f) * effectLevel * effectOverlevelSquared * amount;
            stats.getCRLossPerSecondPercent().modifyMult(modId, shenUtils.lerp(1f, CR_LOSS_MULT, effectOverlevel * effectLevel));
        }
        float peakMult = ship.getMutableStats().getPeakCRDuration().getMult();
        if (peakMult > 0f) {
            stats.getPeakCRDuration().modifyFlat(modId, -odData.totalPeakTimeLoss / peakMult);
        }

        /*
         * sounds
         * engage sound
         */
        if (state == State.IN) {
            odData.deactivated = false;
            if (!odData.activated) {
                if (Global.getSoundPlayer() != null) {
                    Global.getSoundPlayer().playSound("system_temporalshell", 1f + effectOverlevel, 1.15f * effectOverlevel, ship.getLocation(), ZERO);
                }
                odData.activated = true;
            }
        } else {
            odData.activated = false;
        }
        // disengage sound
        if (state == State.OUT) {
            if (!odData.deactivated) {
                if (Global.getSoundPlayer() != null) {
                    Global.getSoundPlayer().playSound("system_temporalshell_off", 1f + effectOverlevel, 1.15f * effectOverlevel, ship.getLocation(), ZERO);
                }
                odData.deactivated = true;
            }
        }

        if (!engine.isPaused() && Global.getSoundPlayer() != null) {
            // main system active sound
            Global.getSoundPlayer().playLoop("system_temporalshell_loop", ship, 1f + effectOverlevel, 1.15f * effectOverlevel * effectLevel, ship.getLocation(), ZERO);

            if ((odData.gauge < overGaugeLevel)) {
                /*
                 * redline warning beep
                 * I've noticed this glitches out sometimes from an outside perspective, probably due to time acceleration
                 * so the redline beep sound is restricted to only when the player is piloting the ship
                 */
                if (player) {
                    Global.getSoundPlayer().playLoop("ui_number_scrolling", ship, 0.4f + (0.25f * (effectOverlevelSquared - 1f)), (2f + (effectOverlevel * 0.5f)) * effectLevel, ship.getLocation(), ZERO);
                }
                // with a bit of sizzle
                Global.getSoundPlayer().playLoop("disintegrator_loop", ship, 1f, (2f + (effectOverlevel * 0.5f)) * effectLevel, ship.getLocation(), ZERO);
            }
        }

        // something special for the background if it's in boss mode - an ominous foghorn
        if (!engine.isPaused() && Global.getSoundPlayer() != null && (isBoss(ship)) && !ship.isHulk()) {
            Global.getSoundPlayer().playLoop("magellan_foghorn", ship, 0.65f, 0.6f, ship.getLocation(), ZERO);
        }

        if ((state == State.COOLDOWN) || (state == State.IDLE) || (odData.gauge < 0f) || odData.shutdown) {

            // system shutdown effects, different from regular overload
            if ((odData.gauge < 0f) && ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT))
                    && ship.getFluxTracker() != null && !ship.getFluxTracker().isOverloaded()) {
                odData.shutdown = true;
                odData.deactivated = true;

                ship.setOverloadColor(SPARKS_RIFT);
                ship.getFluxTracker().beginOverloadWithTotalBaseDuration(OVERLOAD_DUR);

                if (ship.getFluxTracker().showFloaty() || (ship == engine.getPlayerShip())) {
                    ship.getFluxTracker().showOverloadFloatyIfNeeded("Overheat!", OVERLOAD_COLOR_TEXT, 4f, true);
                }

                // shutdown sound
                if (Global.getSoundPlayer() != null) {
                    Global.getSoundPlayer().playSound("disabled_large_crit", 1f, 2.0f * effectOverlevel * volumeShift, ship.getLocation(), ZERO);
                }

                ship.setWeaponGlow(0f, WEAPON_GLOW_RIFT, EnumSet.of(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponType.ENERGY));

                if (ship.getEngineController() != null) {
                    List<ShipEngineAPI> engList = ship.getEngineController().getShipEngines();
                    for (int i = 0; i < engList.size(); i++) {
                        ShipEngineAPI eng = engList.get(i);
                        if (eng.isSystemActivated()) {
                            ship.getEngineController().setFlameLevel(eng.getEngineSlot(), 0f);
                        }
                    }
                }

                Integer overloadSparks = SPARKS_ON_OVERLOAD.get(ship.getHullSize());
                int sparkCount = overloadSparks != null ? overloadSparks : SPARKS_ON_OVERLOAD.get(HullSize.DEFAULT);
                for (int i = 0; i < sparkCount; i++) {
                    Vector2f targetPoint = MathUtils.getRandomPointInCircle(ship.getLocation(), (shipRadius * 0.75f + 15f) * effectOverlevel * sparkIntensity);
                    Vector2f anchorPoint = MathUtils.getRandomPointInCircle(ship.getLocation(), shipRadius);
                    AnchoredEntity anchor = new AnchoredEntity(ship, anchorPoint);
                    float thickness = (float) Math.sqrt(((shipRadius * 0.025f + 5f) * effectOverlevel * sparkIntensity) * MathUtils.getRandomNumberInRange(0.75f, 1.25f)) * 3f;
                    Color coreColor = new Color(SPARKS_RIFT.getRed(), SPARKS_RIFT.getGreen(), SPARKS_RIFT.getBlue(), 255);
                    engine.spawnEmpArcPierceShields(ship, targetPoint, anchor, anchor, DamageType.ENERGY,
                            0f, 0f, shipRadius, null, thickness, coreColor, coreColor);
                }

                engine.addPlugin(new BaseEveryFrameCombatPlugin() {
                    @Override
                    public void advance(float amount, List<InputEventAPI> events) {
                        CombatEngineAPI eng = Global.getCombatEngine();
                        if (eng == null) {
                            return;
                        }
                        if (!ship.isAlive() || ship.getFluxTracker() == null || !ship.getFluxTracker().isOverloadedOrVenting()) {
                            ship.resetOverloadColor();
                            eng.removePlugin(this);
                        }
                    }
                });
                odData.gauge = 0f;
                // Do not immediately regen on the shutdown frame
                stats.getTimeMult().unmodify(modId);
                engine.getTimeMult().unmodify(modId);
                stats.getBeamPDWeaponRangeBonus().unmodify(modId);
                stats.getNonBeamPDWeaponRangeBonus().unmodify(modId);
                stats.getBallisticProjectileSpeedMult().unmodify(modId);
                stats.getEnergyProjectileSpeedMult().unmodify(modId);
                stats.getBallisticRoFMult().unmodify(modId);
                stats.getEnergyWeaponDamageMult().unmodify(modId);
                stats.getWeaponTurnRateBonus().unmodify(modId);
                stats.getBeamWeaponTurnRateBonus().unmodify(modId);
                stats.getMaxSpeed().unmodify(modId);
                stats.getAcceleration().unmodify(modId);
                stats.getDeceleration().unmodify(modId);
                stats.getTurnAcceleration().unmodify(modId);
                stats.getMaxTurnRate().unmodify(modId);
                stats.getCRLossPerSecondPercent().unmodify(modId);
                ship.setWeaponGlow(0f, WEAPON_GLOW_BASE, EnumSet.of(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponType.ENERGY));
                return;
            }

            // resetting active effects
            stats.getBeamPDWeaponRangeBonus().unmodify(modId);
            stats.getNonBeamPDWeaponRangeBonus().unmodify(modId);
            stats.getBallisticProjectileSpeedMult().unmodify(modId);
            stats.getEnergyProjectileSpeedMult().unmodify(modId);

            stats.getBallisticRoFMult().unmodify(modId);
            stats.getEnergyWeaponDamageMult().unmodify(modId);
            stats.getWeaponTurnRateBonus().unmodify(modId);
            stats.getBeamWeaponTurnRateBonus().unmodify(modId);

            stats.getMaxSpeed().unmodify(modId);
            stats.getAcceleration().unmodify(modId);
            stats.getDeceleration().unmodify(modId);
            stats.getTurnAcceleration().unmodify(modId);
            stats.getMaxTurnRate().unmodify(modId);

            stats.getCRLossPerSecondPercent().unmodify(modId);
            if (odData.shutdown || odData.gauge < 0f) {
                stats.getTimeMult().unmodify(modId);
                engine.getTimeMult().unmodify(modId);
            }

            /* Ham-fisted attempt to get rid of that FUCKING glow */
            ship.setWeaponGlow(0f, WEAPON_GLOW_BASE, EnumSet.of(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponType.ENERGY));

            if (ship.controlsLocked()) {
                odData.gauge = 0f;
            } else {
                odData.gauge += (amount / gaugeRegenTime) * effectOverlevel;
                if (odData.gauge > 1f) {
                    odData.gauge = 1f;
                }
            }

            return;
        }

        /* WTF? */
        if (effectLevel <= 0f) {
            if (odData.unbugify) {
                if (ship.getSystem() != null) {
                    ship.getSystem().deactivate();
                }
            } else {
                odData.unbugify = true;
            }
            return;
        } else {
            odData.unbugify = false;
        }

        // no gauge drain when deactivating
        if (state != State.OUT) {
            odData.gauge -= amount / (gaugeDrainTime);
        }

        if ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT)) {
            /*
             * blueshift starts a bit earlier to make it more obvious
             * gauge starts at 1 and ends at 0
             */
            int weaponGlowRed = shenUtils.clamp255((int) shenUtils.lerp(WEAPON_GLOW_BASE.getRed(),WEAPON_GLOW_RIFT.getRed(),fastColorChange * effectLevel));
            int weaponGlowGreen = shenUtils.clamp255((int) shenUtils.lerp(WEAPON_GLOW_BASE.getGreen(),WEAPON_GLOW_RIFT.getGreen(),fastColorChange * effectLevel));
            int weaponGlowBlue = shenUtils.clamp255((int) shenUtils.lerp(WEAPON_GLOW_BASE.getBlue(),WEAPON_GLOW_RIFT.getBlue(),fastColorChange * effectLevel));
            int weaponGlowAlpha = shenUtils.clamp255((int) shenUtils.lerp(WEAPON_GLOW_BASE.getAlpha(),WEAPON_GLOW_RIFT.getAlpha(),fastColorChange * effectLevel));

            // weapon glow
            Color adaptiveWeaponGlow = new Color (weaponGlowRed,weaponGlowGreen,weaponGlowBlue,weaponGlowAlpha);
            ship.setWeaponGlow(
                    effectLevel,
                    adaptiveWeaponGlow,
                    EnumSet.of(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponType.ENERGY)
            );

            // engine color shift on redline
            if (effectOverlevel > 1f && ship.getEngineController() != null) {
                ship.getEngineController().fadeToOtherColor(
                        this,
                        ENGINE_COLOR_RIFT,
                        CONTRAIL_COLOR_RIFT,
                        (float) Math.sqrt(effectOverlevel - 1f) * 1.23f,
                        effectLevel
                );
                ship.getEngineController().extendFlame(
                        this,
                        (float)Math.sqrt(effectOverlevel) * effectLevel,
                        (float)Math.sqrt(effectOverlevel) * effectLevel,
                        (float)Math.sqrt(effectOverlevel) * effectLevel
                );
            }
        }

        odData.interval.advance(amount);
        if (odData.interval.intervalElapsed()) {
            if (effectOverlevel > 1f) {
                /*
                 * new jitter effect, based on temporal shell
                 * sin is more aggressive than regular effectOverlevel, with more happening towards the end compared to square root
                 */
                float jitterLevel = (float) (effectLevel * Math.sin(0.785f * (effectOverlevel - 1f)) * 2f);
                float jitterRangeBonus = 0;
                float maxRangeBonus = 10f;
                if (state == State.IN) {
                    jitterRangeBonus = maxRangeBonus;
                } else if (state == State.ACTIVE) {
                    jitterRangeBonus = maxRangeBonus;
                } else if (state == State.OUT) {
                    jitterRangeBonus = jitterLevel * maxRangeBonus;
                }
                jitterLevel = (float) Math.sqrt(Math.max(0f, jitterLevel));

                ship.setJitter(this, JITTER_COLOR, jitterLevel, 3, 0f, 0f + jitterRangeBonus);
                ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel, 25, 0f, 10f + jitterRangeBonus);
            }

            // sparks on system activation
            Float sparkChance = BASE_SPARK_CHANCE_PER_TICK.get(ship.getHullSize());
            float baseSparkChance = sparkChance != null ? sparkChance : BASE_SPARK_CHANCE_PER_TICK.get(HullSize.DEFAULT);
            if (Math.random() < baseSparkChance * effectLevelSquared * effectOverlevelSquared * sparkIntensity) {
                float targetAngle = (float) Math.random() * 360f;
                Vector2f targetPointPre = MathUtils.getPointOnCircumference(ship.getLocation(), shipRadius * 2f, targetAngle);
                Vector2f anchorPoint = CollisionUtils.getCollisionPoint(targetPointPre, ship.getLocation(), ship);

                if (anchorPoint != null) {
                    float sparkLen = (shipRadius * 0.05f + 10f) * MathUtils.getRandomNumberInRange(0.75f, 1.25f) * sparkIntensity * effectOverlevelSquared * 0.5f;
                    Vector2f targetPoint = MathUtils.getPointOnCircumference(ship.getLocation(),MathUtils.getDistance(ship.getLocation(), anchorPoint) + sparkLen,targetAngle);
                    AnchoredEntity anchor = new AnchoredEntity(ship, anchorPoint);
                    float thickness = (float) Math.sqrt(sparkLen) * 3f;
                    // blueshift starts a bit earlier to make it more obvious
                    int sparksRed = shenUtils.clamp255((int) shenUtils.lerp(SPARKS_BASE.getRed(),SPARKS_RIFT.getRed(),fastColorChange * effectLevel));
                    int sparksGreen = shenUtils.clamp255((int) shenUtils.lerp(SPARKS_BASE.getGreen(),SPARKS_RIFT.getGreen(),fastColorChange * effectLevel));
                    int sparksBlue = shenUtils.clamp255((int) shenUtils.lerp(SPARKS_BASE.getBlue(),SPARKS_RIFT.getBlue(),fastColorChange * effectLevel));

                    Color coreColor = new Color(sparksRed,sparksGreen,sparksBlue,125);
                    engine.spawnEmpArcPierceShields(
                            ship,
                            targetPoint,
                            anchor,
                            anchor,
                            DamageType.ENERGY,
                            0f,
                            0f,
                            sparkLen * 2f,
                            null,
                            thickness,
                            coreColor,
                            coreColor
                    );
                }
            }
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        ShipAPI ship = (stats != null && stats.getEntity() instanceof ShipAPI) ? (ShipAPI) stats.getEntity() : null;
        String modId = (ship != null) ? id + "_" + ship.getId() : id;

        if (stats != null) {
            stats.getBeamPDWeaponRangeBonus().unmodify(modId);
            stats.getNonBeamPDWeaponRangeBonus().unmodify(modId);
            stats.getEnergyWeaponDamageMult().unmodify(modId);
            stats.getBallisticRoFMult().unmodify(modId);
            stats.getBallisticWeaponRangeBonus().unmodify(modId);
            stats.getEnergyWeaponRangeBonus().unmodify(modId);
            stats.getBallisticProjectileSpeedMult().unmodify(modId);
            stats.getEnergyProjectileSpeedMult().unmodify(modId);
            stats.getWeaponTurnRateBonus().unmodify(modId);
            stats.getBeamWeaponTurnRateBonus().unmodify(modId);
            stats.getTimeMult().unmodify(modId);
            stats.getMaxSpeed().unmodify(modId);
            stats.getAcceleration().unmodify(modId);
            stats.getDeceleration().unmodify(modId);
            stats.getTurnAcceleration().unmodify(modId);
            stats.getMaxTurnRate().unmodify(modId);
            stats.getCRLossPerSecondPercent().unmodify(modId);
            stats.getPeakCRDuration().unmodify(modId);
        }

        if (Global.getCombatEngine() != null) {
            Global.getCombatEngine().getTimeMult().unmodify(modId);
        }
    }

    @Override
    public boolean isUsable(ShipSystemAPI system, ShipAPI ship) {
        OverdriveData odData = getData(ship);
        if (odData != null && odData.shutdown) {
            return false;
        }
        return isUsable(ship, system);
    }

    @Override
    public String getInfoText(ShipSystemAPI system, ShipAPI ship) {
        if (system == null || ship == null) {
            return null;
        }
        float overGaugeLevel = OVER_GAUGE_LEVEL;
        float gauge = getGauge(ship);
        OverdriveData odData = getData(ship);

        int displayGauge = Math.round(100f * Math.max(0f, gauge));
        if (odData != null && odData.shutdown) {
            return "OVERHEATED";
        }
        if ((gauge < overGaugeLevel) && system.isOn()) {
            CombatEngineAPI engine = Global.getCombatEngine();
            long count200ms = engine != null ? (long) Math.floor(engine.getTotalElapsedTime(true) / 0.2f) : 0L;
            if (count200ms % 2L == 0L) {
                return "" + displayGauge + "% - WARNING!";
            } else {
                return "" + displayGauge + "% - ";
            }
        }
        if (((gauge < overGaugeLevel) && !system.isOn()) || system.isCoolingDown()) {
            return "" + displayGauge + "%";
        }
        if (system.isActive()) {
            return "" + displayGauge + "% - ENGAGED";
        }
        return "" + displayGauge + "% - ALL OK";
    }

    @Override
    public StatusData getStatusData(int index, State state, float effectLevel) {
        float overGaugeLevel = OVER_GAUGE_LEVEL;
        float maxOverlevel = MAX_OVERLEVEL;
        CombatEngineAPI engine = Global.getCombatEngine();
        float curGauge = (engine != null && engine.getPlayerShip() != null) ? getGauge(engine.getPlayerShip()) : 1f;
        float effectOverlevel = 1f;
        if ((curGauge < overGaugeLevel)) {
            effectOverlevel = 1f / shenUtils.lerp(1f / maxOverlevel, 1f, Math.max(0f, curGauge) / overGaugeLevel);
        }
        float redline = Math.min(1f, Math.max(0f, (effectOverlevel - 1f) * 0.5f));
        float maneuverMult = shenUtils.lerp(MANEUVERABILITY_MALUS, MANEUVERABILITY_BONUS, (redline * effectLevel));
        float combatReadinessMult = (shenUtils.lerp(1f, CR_LOSS_MULT, effectLevel * effectOverlevel) - 1f) * 100f;
        float rangeMult = shenUtils.lerp(PASSIVE_RANGE_BONUS * (0.5f + (curGauge * 0.5f)), ACTIVE_RANGE_BONUS, effectLevel);

        // maneuverability
        if (index == 0) {
            if ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT)) {
                if (maneuverMult < 0f) {
                    return new StatusData("maneuverability" + " " + Math.round(maneuverMult) + "%", true);
                }
                if (maneuverMult >= 0f) {
                    return new StatusData("maneuverability" + " +" + Math.round(maneuverMult) + "%", false);
                }
            }
        }

        // CR loss
        if (index == 1) {
            if ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT)) {
                return new StatusData("CR degradation" + " +" + Math.round(combatReadinessMult) + "%", true);
            }
        }

        // range increase
        if (index == 2) {
            return new StatusData("range increase" + " +" + Math.round(rangeMult) + "%", false);
        }

        // time acceleration
        if (index == 3) {
            if ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT)) {
                return new StatusData("time flow altered", false);
            }
        }

        // more generic weapons improved status rather than in-depth
        if (index == 4) {
            if ((state == State.IN) || (state == State.ACTIVE) || (state == State.OUT)) {
                return new StatusData("weapons improved", false);
            }
        }

        return null;
    }

    public static float getGauge(ShipAPI ship) {
        if ((ship == null) || (ship.getSystem() == null) || (Global.getCombatEngine() == null)
                || (Global.getCombatEngine().getCustomData() == null)) {
            return 1f;
        }

        Object data = Global.getCombatEngine().getCustomData().get(DATA_KEY_ID + ship.getId());
        if (data instanceof OverdriveData) {
            OverdriveData odData = (OverdriveData) data;
            return odData.gauge;
        }
        return 1f;
    }

    /* Returns the same regardless of whether the system is on or not */
    /**
     * CTD - apparently for gauge, I needed to add in the reference to this script for it to work
     */
    public static float getOverlevel(ShipAPI ship) {
        if ((ship == null) || (ship.getSystem() == null)) {
            return 0f;
        }

        float overGaugeLevel = 0.5f;
        float maxOverlevel = 3f;
        final float gauge = Math.max(0f, magellan_anomalousOverdriveStats.getGauge(ship));

        float effectOverlevel = 1f;
        if (gauge < overGaugeLevel) {
            effectOverlevel = 1f / shenUtils.lerp(1f / maxOverlevel, 1f, gauge / overGaugeLevel);
        }
        return effectOverlevel;
    }

    public static boolean isUsable(ShipAPI ship, ShipSystemAPI system) {
        if ((ship == null) || (system == null)) {
            return false;
        }

        OverdriveData odData = getData(ship);
        if (odData != null && odData.shutdown) {
            return false;
        }

        float overGaugeLevel = OVER_GAUGE_LEVEL;

        float gauge = getGauge(ship);

        return !((gauge < overGaugeLevel) && !system.isActive());
    }

    private static class OverdriveData {
        float gauge = 1f;
        boolean activated = false;
        boolean deactivated = false;
        boolean shutdown = false;
        float totalPeakTimeLoss = 0f;
        boolean unbugify = false;
        final IntervalUtil interval = new IntervalUtil(TICK_TIME, TICK_TIME);
    }

    public static boolean isRedline(ShipAPI ship) {
        return ship != null && magellan_anomalousOverdriveStats.getGauge(ship) < 0.5f;
    }

}

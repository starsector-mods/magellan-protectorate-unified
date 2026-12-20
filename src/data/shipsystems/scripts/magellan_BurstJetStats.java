package data.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.plugins.ShipSystemStatsScript;

public class magellan_BurstJetStats
extends BaseShipSystemScript {
    public static final float MAX_SPEED_FLAT = 140.0f;
    public static final float FIGHTER_MAX_SPEED_FLAT = 120.0f;
    public static final float MAX_SPEED_PERCENT = 15.0f;
    public static final float ACCEL_FLAT = 150.0f;
    public static final float DECEL_FLAT = 100.0f;
    public static final float TURN_RATE_FLAT = 40.0f;
    public static final float TURN_ACCEL_FLAT = 80.0f;
    public static final float TURN_PERCENT = 100.0f;

    private String getString(String key) {
        return Global.getSettings().getString("System", "magellan_" + key);
    }

    public void apply(MutableShipStatsAPI stats, String id, ShipSystemStatsScript.State state, float effectLevel) {
        if (stats == null) {
            return;
        }
        boolean isFighter = stats.getEntity() instanceof ShipAPI && ((ShipAPI)stats.getEntity()).isFighter();
        float speedFlat = isFighter ? FIGHTER_MAX_SPEED_FLAT : MAX_SPEED_FLAT;

        if (state == ShipSystemStatsScript.State.OUT) {
            stats.getMaxSpeed().unmodifyFlat(id);
            stats.getAcceleration().unmodify(id);
            stats.getDeceleration().unmodifyFlat(id);
            stats.getTurnAcceleration().unmodify(id);
            stats.getMaxTurnRate().unmodifyFlat(id);
            stats.getMaxSpeed().modifyPercent(id, MAX_SPEED_PERCENT * effectLevel);
            stats.getMaxTurnRate().modifyPercent(id, TURN_PERCENT * effectLevel);
            stats.getDeceleration().modifyPercent(id, TURN_PERCENT * effectLevel);
        } else {
            stats.getMaxSpeed().modifyFlat(id, speedFlat * effectLevel);
            stats.getMaxSpeed().modifyPercent(id, MAX_SPEED_PERCENT * effectLevel);
            stats.getAcceleration().modifyFlat(id, ACCEL_FLAT * effectLevel);
            stats.getDeceleration().modifyFlat(id, DECEL_FLAT * effectLevel);
            stats.getTurnAcceleration().modifyFlat(id, TURN_ACCEL_FLAT * effectLevel);
            stats.getTurnAcceleration().modifyPercent(id, TURN_PERCENT * effectLevel);
            stats.getMaxTurnRate().modifyFlat(id, TURN_RATE_FLAT * effectLevel);
            stats.getMaxTurnRate().modifyPercent(id, TURN_PERCENT * effectLevel);
        }
        if (stats.getEntity() instanceof ShipAPI && Global.getCombatEngine() != null && Global.getCombatEngine().getCustomData() != null) {
            ShipAPI ship = (ShipAPI)stats.getEntity();
            String key = ship.getId() + "_" + id;
            Object test = Global.getCombatEngine().getCustomData().get(key);
            if (state == ShipSystemStatsScript.State.IN) {
                if (test == null && effectLevel > 0.3f) {
                    Global.getCombatEngine().getCustomData().put(key, new Object());
                    if (ship.getEngineController() != null) {
                        ship.getEngineController().getExtendLengthFraction().advance(1.0f);
                        for (ShipEngineControllerAPI.ShipEngineAPI engine : ship.getEngineController().getShipEngines()) {
                            if (!engine.isSystemActivated()) continue;
                            ship.getEngineController().setFlameLevel(engine.getEngineSlot(), 1.0f);
                        }
                    }
                }
            } else {
                Global.getCombatEngine().getCustomData().remove(key);
            }
        }
    }

    public void unapply(MutableShipStatsAPI stats, String id) {
        if (stats == null) {
            return;
        }
        stats.getMaxSpeed().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
    }

    public ShipSystemStatsScript.StatusData getStatusData(int index, ShipSystemStatsScript.State state, float effectLevel) {
        if (index == 0) {
            return new ShipSystemStatsScript.StatusData(this.getString("burstjet_str1"), false);
        }
        if (index == 1) {
            return new ShipSystemStatsScript.StatusData(this.getString("burstjet_str2"), false);
        }
        return null;
    }
}


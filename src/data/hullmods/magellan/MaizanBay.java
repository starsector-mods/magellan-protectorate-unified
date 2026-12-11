package data.hullmods.magellan;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import data.hullmods.MagellanBlockedHullmodDisplayScript;

import java.util.HashSet;
import java.util.Set;

public class MaizanBay extends BaseHullMod {

    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>();

    static {
        BLOCKED_HULLMODS.add("converted_hangar");
        BLOCKED_HULLMODS.add("roider_fighterClamps");
        BLOCKED_HULLMODS.add("vice_adaptive_drone_bay");
    }

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        // Conflicting hullmods are removed via variant.removeMod() in applyEffectsAfterShipCreation
        // so MagellanBlockedHullmodDisplayScript can notify the player properly.
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getVariant() == null) return;

        for (String mod : BLOCKED_HULLMODS) {
            if (ship.getVariant().hasHullMod(mod)) {
                ship.getVariant().removeMod(mod);
                MagellanBlockedHullmodDisplayScript.showBlocked(ship);
            }
        }

        if (ship.getHullSpec() != null
                && Global.getSettings() != null
                && Global.getSettings().getModManager() != null
                && Global.getSettings().getModManager().isModEnabled("MagicLib")) {
            MagicLibSubsystemHelper.addAreaDefenseSubsystem(ship);
        }
    }

    private static final class MagicLibSubsystemHelper {
        private static void addAreaDefenseSubsystem(ShipAPI ship) {
            java.util.List<org.magiclib.subsystems.MagicSubsystem> existing =
                    org.magiclib.subsystems.MagicSubsystemsManager.getSubsystemsForShipCopy(ship);
            boolean alreadyHas = false;
            if (existing != null) {
                for (org.magiclib.subsystems.MagicSubsystem sub : existing) {
                    if (sub instanceof data.shipsystems.subsystems.MagellanAreaDefenseSubsystem) {
                        alreadyHas = true;
                        break;
                    }
                }
            }
            if (!alreadyHas) {
                org.magiclib.subsystems.MagicSubsystemsManager.addSubsystemToShip(
                        ship, new data.shipsystems.subsystems.MagellanAreaDefenseSubsystem(ship));
            }
        }
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        for (String mod : BLOCKED_HULLMODS) {
            if (ship.getVariant().hasHullMod(mod)) return false;
        }
        return super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return "Cannot be installed";
        for (String mod : BLOCKED_HULLMODS) {
            if (ship.getVariant().hasHullMod(mod)) {
                return "Incompatible with other converted hangar systems";
            }
        }
        return super.getUnapplicableReason(ship);
    }
}

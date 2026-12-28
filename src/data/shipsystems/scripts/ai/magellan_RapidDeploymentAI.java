package data.shipsystems.scripts.ai;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAIScript;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

public class magellan_RapidDeploymentAI implements ShipSystemAIScript {
    private static final float ENEMY_COMBAT_RADIUS = 3000f;

    private ShipAPI ship;
    private ShipSystemAPI system;
    private ShipwideAIFlags flags;
    private CombatEngineAPI engine;
    private final IntervalUtil tracker = new IntervalUtil(0.5f, 1f);

    @Override
    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.system = system;
        this.flags = flags;
        this.engine = engine;
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        if (engine == null || engine.isPaused() || ship == null || !ship.isAlive() || ship.isHulk()
                || system == null || system.isOutOfAmmo()
                || (ship.getFluxTracker() != null && ship.getFluxTracker().isOverloadedOrVenting())) {
            return;
        }
        if (system.isActive() || system.getCooldownRemaining() > 0) return;

        tracker.advance(amount);
        if (!tracker.intervalElapsed()) return;

        if (!isEnemyInTheater()) return;

        int totalFighters = 0;
        int aliveFighters = 0;
        int wipedWings = 0;
        int trackedWingCount = 0;

        if (ship.getAllWings() == null) return;
        for (FighterWingAPI wing : ship.getAllWings()) {
            if (wing == null || wing.getSpec() == null || wing.getWingMembers() == null) {
                continue;
            }
            if ("magellan_swarmfighter_wing".equals(wing.getWingId())) {
                continue;
            }

            trackedWingCount++;
            totalFighters += wing.getSpec().getNumFighters();
            aliveFighters += wing.getWingMembers().size();

            if (wing.getWingMembers().isEmpty()) {
                wipedWings++;
            }
        }

        if (totalFighters == 0) return;

        float fractionAlive = (float) aliveFighters / (float) totalFighters;

        // Trigger if <= 15% tracked fighters remain alive, or strictly more than half of wings are wiped out
        if (fractionAlive <= 0.15f || (trackedWingCount > 0 && wipedWings > (trackedWingCount / 2f))) {
            ship.useSystem();
        }
    }

    private boolean isEnemyInTheater() {
        if (flags != null && flags.hasFlag(AIFlags.HAS_INCOMING_DAMAGE)) {
            return true;
        }
        if (engine.getShips() == null) {
            return true;
        }
        float maxSq = ENEMY_COMBAT_RADIUS * ENEMY_COMBAT_RADIUS;
        Vector2f loc = ship.getLocation();
        for (ShipAPI other : engine.getShips()) {
            if (other == null || !other.isAlive() || other.isHulk() || other.isRetreating()) continue;
            if (other.getOwner() == ship.getOwner() || other.isShuttlePod()) continue;
            float dx = other.getLocation().x - loc.x;
            float dy = other.getLocation().y - loc.y;
            if (dx * dx + dy * dy <= maxSq) {
                return true;
            }
        }
        return false;
    }
}

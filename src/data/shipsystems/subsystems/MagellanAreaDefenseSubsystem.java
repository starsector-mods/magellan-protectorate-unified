package data.shipsystems.subsystems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystem;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class MagellanAreaDefenseSubsystem extends MagicSubsystem {

    public static final int CANISTERS_PER_PORT = 4;
    public static final float BURST_INTERVAL = 0.075f; // Sequential delay between canister waves

    private static final Color SMOKE_COLOR = new Color(110, 110, 110, 150);
    private static final Color FLASH_COLOR = new Color(255, 180, 80);

    private int burstsRemaining = 0;
    private float burstTimer = 0f;
    private float aiTimer = 0.15f;
    private List<WeaponSlotAPI> cachedSystemSlots = null;

    public MagellanAreaDefenseSubsystem(ShipAPI ship) {
        super(ship);
    }

    @Override
    public String getDisplayText() {
        return "Area Defense Charges";
    }

    @Override
    public boolean hasCharges() {
        return true;
    }

    @Override
    public int calcMaxCharges() {
        return 2;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return 20f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 3f;
    }

    @Override
    public float getBaseActiveDuration() {
        return 0.30f;
    }

    @Override
    public boolean canActivate() {
        return ship != null && ship.isAlive()
                && (ship.getFluxTracker() == null || !ship.getFluxTracker().isOverloadedOrVenting());
    }

    @Override
    public void onActivate() {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || ship == null || !ship.isAlive()) return;

        burstsRemaining = CANISTERS_PER_PORT;
        burstTimer = 0f;

        fireBurstWave(0);
        burstsRemaining--;
        burstTimer = BURST_INTERVAL;
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        super.advance(amount, isPaused);
        if (isPaused || ship == null || !ship.isAlive()) return;

        if (burstsRemaining > 0) {
            if (ship.getFluxTracker() != null && ship.getFluxTracker().isOverloadedOrVenting()) {
                burstsRemaining = 0;
                return;
            }
            burstTimer -= amount;
            while (burstTimer <= 0f && burstsRemaining > 0) {
                int waveIndex = CANISTERS_PER_PORT - burstsRemaining;
                fireBurstWave(waveIndex);
                burstsRemaining--;
                burstTimer += BURST_INTERVAL;
            }
        }
    }

    private List<WeaponSlotAPI> getSystemSlots() {
        if (cachedSystemSlots == null && ship != null && ship.getHullSpec() != null) {
            List<WeaponSlotAPI> all = ship.getHullSpec().getAllWeaponSlotsCopy();
            List<WeaponSlotAPI> sys = new ArrayList<>();
            if (all != null) {
                for (WeaponSlotAPI slot : all) {
                    if (slot != null && slot.isSystemSlot()) {
                        sys.add(slot);
                    }
                }
            }
            cachedSystemSlots = sys;
        }
        return cachedSystemSlots;
    }

    private void fireBurstWave(int waveIndex) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || ship == null || !ship.isAlive()) return;

        List<WeaponSlotAPI> slots = getSystemSlots();
        if (slots == null || slots.isEmpty()) return;

        boolean fired = false;
        for (WeaponSlotAPI slot : slots) {
            Vector2f loc = slot.computePosition(ship);
            float baseAngle = slot.getAngle() + ship.getFacing();
            float waveSpread = -18f + (12f * waveIndex) + (float) ((Math.random() - 0.5f) * 6f);
            float angle = baseAngle + waveSpread;

            Object spawned = engine.spawnProjectile(
                    ship, null, "magellan_flakpod_wpn", loc, angle, ship.getVelocity()
            );

            if (spawned instanceof DamagingProjectileAPI) {
                engine.addSmokeParticle(loc, ship.getVelocity(), 22f, 0.75f, 0.5f, SMOKE_COLOR);
                engine.addHitParticle(loc, ship.getVelocity(), 28f, 0.8f, 0.1f, FLASH_COLOR);
                fired = true;
            }
        }

        if (fired && Global.getSoundPlayer() != null) {
            try {
                float pitch = 0.95f + 0.05f * waveIndex;
                Global.getSoundPlayer().playSound("system_canister_flak_fire", pitch, 1.0f, ship.getLocation(), ship.getVelocity());
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public boolean shouldActivateAI(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || ship == null || !ship.isAlive()) return false;
        if (ship.getFluxTracker() != null && ship.getFluxTracker().isOverloadedOrVenting()) return false;

        // Throttle full missile/ship scan while remaining responsive when called with large dt
        aiTimer += Math.max(0f, amount);
        if (aiTimer < 0.15f) {
            return false;
        }
        aiTimer = 0f;

        Vector2f shipLoc = ship.getLocation();
        int hostileMissileCount = 0;

        if (engine.getMissiles() != null) {
            for (MissileAPI missile : engine.getMissiles()) {
                if (missile == null || missile.isFlare() || missile.isFizzling()) continue;
                if (missile.getOwner() != ship.getOwner()) {
                    float distSq = MathUtils.getDistanceSquared(shipLoc, missile.getLocation());
                    if (distSq < (750f * 750f)) {
                        hostileMissileCount++;
                        if (hostileMissileCount >= 2 || distSq < (450f * 450f)) {
                            return true;
                        }
                    }
                }
            }
        }

        if (engine.getShips() != null) {
            for (ShipAPI other : engine.getShips()) {
                if (other == null || !other.isAlive() || other.isHulk() || other.isRetreating()
                        || other.isPhased() || other.isShuttlePod()) continue;
                if (other.getOwner() != ship.getOwner() && (other.isFighter() || other.isDrone())) {
                    float distSq = MathUtils.getDistanceSquared(shipLoc, other.getLocation());
                    if (distSq < (500f * 500f)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}

package data.shipsystems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.CombatAssignmentType;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.CombatTaskManagerAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.plugins.ShipSystemStatsScript;
import data.shipsystems.ai.magellan_anomalousOverdriveAI;
import data.shipsystems.scripts.magellan_BurstJetStats;
import data.shipsystems.scripts.magellan_MissileDroneStats;
import data.shipsystems.scripts.magellan_RapidDeploymentStats;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class ShipSystemsBalanceAndGuardsTest {

    private MockedStatic<Global> globalMock;
    private SettingsAPI settingsMock;
    private CombatEngineAPI engineMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        settingsMock = mock(SettingsAPI.class);
        engineMock = mock(CombatEngineAPI.class);
        globalMock.when(Global::getSettings).thenReturn(settingsMock);
        globalMock.when(Global::getCombatEngine).thenReturn(engineMock);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
    }

    @Test
    public void testAnomalousOverdrive_IsBossNullGuardsAndRebalancedConstants() {
        assertFalse(magellan_anomalousOverdriveStats.isBoss(null));

        ShipAPI shipNoVariant = mock(ShipAPI.class);
        when(shipNoVariant.getVariant()).thenReturn(null);
        assertFalse(magellan_anomalousOverdriveStats.isBoss(shipNoVariant));

        ShipAPI normalShip = mock(ShipAPI.class);
        ShipVariantAPI normalVariant = mock(ShipVariantAPI.class);
        when(normalShip.getVariant()).thenReturn(normalVariant);
        when(normalVariant.hasHullMod("magellan_ancientWrath")).thenReturn(false);
        assertFalse(magellan_anomalousOverdriveStats.isBoss(normalShip));

        ShipAPI bossShip = mock(ShipAPI.class);
        ShipVariantAPI bossVariant = mock(ShipVariantAPI.class);
        when(bossShip.getVariant()).thenReturn(bossVariant);
        when(bossVariant.hasHullMod("magellan_ancientWrath")).thenReturn(true);
        assertTrue(magellan_anomalousOverdriveStats.isBoss(bossShip));

        assertEquals(10f, magellan_anomalousOverdriveStats.PASSIVE_RANGE_BONUS, 0.001f);
        assertEquals(15f, magellan_anomalousOverdriveStats.BOSS_PASSIVE_RANGE_BONUS, 0.001f);
        assertEquals(25f, magellan_anomalousOverdriveStats.ACTIVE_RANGE_BONUS, 0.001f);
        assertEquals(35f, magellan_anomalousOverdriveStats.BOSS_ACTIVE_RANGE_BONUS, 0.001f);
        assertEquals(15f, magellan_anomalousOverdriveStats.BALLISTIC_ROF, 0.001f);
        assertEquals(15f, magellan_anomalousOverdriveStats.ENERGY_DMG_BONUS, 0.001f);
        assertEquals(20f, magellan_anomalousOverdriveStats.PROJ_SPEED_BONUS, 0.001f);
        assertEquals(5f, magellan_anomalousOverdriveStats.PASSIVE_TIME_ACCELERATION, 0.001f);
        assertEquals(50f, magellan_anomalousOverdriveStats.ACTIVE_TIME_ACCELERATION, 0.001f);
        assertEquals(10f, magellan_anomalousOverdriveStats.BOSS_PASSIVE_TIME_ACCELERATION, 0.001f);
        assertEquals(75f, magellan_anomalousOverdriveStats.BOSS_ACTIVE_TIME_ACCELERATION, 0.001f);
        assertEquals(40f, magellan_anomalousOverdriveStats.SPEED_BONUS, 0.001f);
        assertEquals(60f, magellan_anomalousOverdriveStats.MANEUVERABILITY_BONUS, 0.001f);
    }

    @Test
    public void testBurstJetStats_ShipAndFighterTunedValues() {
        magellan_BurstJetStats script = new magellan_BurstJetStats();

        // Standard ship
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.isFighter()).thenReturn(false);
        when(ship.getId()).thenReturn("ship_1");
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat accel = mock(MutableStat.class);
        MutableStat decel = mock(MutableStat.class);
        MutableStat turnAccel = mock(MutableStat.class);
        MutableStat maxTurn = mock(MutableStat.class);

        when(stats.getEntity()).thenReturn(ship);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getAcceleration()).thenReturn(accel);
        when(stats.getDeceleration()).thenReturn(decel);
        when(stats.getTurnAcceleration()).thenReturn(turnAccel);
        when(stats.getMaxTurnRate()).thenReturn(maxTurn);
        when(engineMock.getCustomData()).thenReturn(new java.util.HashMap<>());

        script.apply(stats, "burst", ShipSystemStatsScript.State.ACTIVE, 1.0f);
        verify(maxSpeed).modifyFlat("burst", 140.0f);
        verify(maxSpeed).modifyPercent("burst", 15.0f);
        verify(accel).modifyFlat("burst", 150.0f);
        verify(decel).modifyFlat("burst", 100.0f);
        verify(maxTurn).modifyFlat("burst", 40.0f);
        verify(maxTurn).modifyPercent("burst", 100.0f);

        // Fighter
        ShipAPI fighter = mock(ShipAPI.class);
        when(fighter.isFighter()).thenReturn(true);
        when(fighter.getId()).thenReturn("ftr_1");
        MutableShipStatsAPI fStats = mock(MutableShipStatsAPI.class);
        MutableStat fMaxSpeed = mock(MutableStat.class);
        when(fStats.getEntity()).thenReturn(fighter);
        when(fStats.getMaxSpeed()).thenReturn(fMaxSpeed);
        when(fStats.getAcceleration()).thenReturn(mock(MutableStat.class));
        when(fStats.getDeceleration()).thenReturn(mock(MutableStat.class));
        when(fStats.getTurnAcceleration()).thenReturn(mock(MutableStat.class));
        when(fStats.getMaxTurnRate()).thenReturn(mock(MutableStat.class));

        script.apply(fStats, "burst_ftr", ShipSystemStatsScript.State.ACTIVE, 1.0f);
        verify(fMaxSpeed).modifyFlat("burst_ftr", 120.0f);
        verify(fMaxSpeed).modifyPercent("burst_ftr", 15.0f);
    }

    @Test
    public void testRapidDeploymentStats_ScalesStatusDataByEffectLevel() {
        magellan_RapidDeploymentStats script = new magellan_RapidDeploymentStats();
        ShipSystemStatsScript.StatusData full = script.getStatusData(0, ShipSystemStatsScript.State.ACTIVE, 1.0f);
        ShipSystemStatsScript.StatusData half = script.getStatusData(0, ShipSystemStatsScript.State.IN, 0.5f);
        ShipSystemStatsScript.StatusData zero = script.getStatusData(0, ShipSystemStatsScript.State.IDLE, 0.0f);

        assertNotNull(full);
        assertNotNull(half);
        assertNotNull(zero);
        assertTrue(full.text.contains("75%"));
        assertTrue(half.text.contains("38%"));
        assertTrue(zero.text.contains("0%"));
    }

    @Test
    public void testDroneMissileScript_ClampsJitterFractionAboveOne() {
        ShipAPI drone = mock(ShipAPI.class);
        MissileAPI missile = mock(MissileAPI.class);
        ShipEngineControllerAPI engineController = mock(ShipEngineControllerAPI.class);

        when(drone.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(drone.getVelocity()).thenReturn(new Vector2f(0f, 0f));
        when(drone.getEngineController()).thenReturn(engineController);
        when(drone.isHulk()).thenReturn(false);
        when(drone.getHitpoints()).thenReturn(100f);

        when(missile.getLocation()).thenReturn(new Vector2f(10000f, 0f));
        when(missile.getStart()).thenReturn(new Vector2f(0f, 0f));
        when(missile.getVelocity()).thenReturn(new Vector2f(100f, 0f));
        when(missile.getMaxRange()).thenReturn(100f); // dist / maxRange = 100.0 (> 1.0, would previously throw Color alpha > 255)
        when(missile.getFlightTime()).thenReturn(50f);
        when(missile.getMaxFlightTime()).thenReturn(1f);
        when(missile.getHitpoints()).thenReturn(100f);
        when(missile.isFizzling()).thenReturn(false);
        when(missile.didDamage()).thenReturn(false);

        DroneStrikeLevellerStats.DroneMissileScript levScript = new DroneStrikeLevellerStats.DroneMissileScript(drone, missile);
        assertDoesNotThrow(() -> levScript.advance(0.1f));

        magellan_MissileDroneStats.DroneMissileScript mslScript = new magellan_MissileDroneStats.DroneMissileScript(drone, missile);
        assertDoesNotThrow(() -> mslScript.advance(0.1f));
    }

    @Test
    public void testAnomalousOverdrive_FrameZeroGaugeAndRetreatAI() {
        ShipAPI ship = mock(ShipAPI.class);
        ShipSystemAPI system = mock(ShipSystemAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipwideAIFlags flags = new ShipwideAIFlags();

        when(ship.getId()).thenReturn("duncan_frame0");
        when(ship.isAlive()).thenReturn(true);
        when(ship.isHulk()).thenReturn(false);
        when(ship.getOwner()).thenReturn(0);
        when(ship.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(ship.getCollisionRadius()).thenReturn(100f);
        when(ship.getHullLevel()).thenReturn(1.0f);
        when(ship.getCurrentCR()).thenReturn(0.7f);
        when(ship.getSystem()).thenReturn(system);
        when(ship.getVariant()).thenReturn(variant);
        when(ship.getFluxTracker()).thenReturn(flux);
        when(flux.isOverloadedOrVenting()).thenReturn(false);
        when(variant.hasHullMod("magellan_ancientWrath")).thenReturn(false);
        when(engineMock.getCustomData()).thenReturn(new java.util.HashMap<>());
        when(engineMock.isPaused()).thenReturn(false);

        // Frame-0 gauge must start at 1.0f (matching OverdriveData.gauge)
        assertEquals(1.0f, magellan_anomalousOverdriveStats.getGauge(ship), 0.001f);

        ShipAPI enemy = mock(ShipAPI.class);
        when(enemy.isAlive()).thenReturn(true);
        when(enemy.isHulk()).thenReturn(false);
        when(enemy.isPhased()).thenReturn(false);
        when(enemy.getOwner()).thenReturn(1);
        when(enemy.getLocation()).thenReturn(new Vector2f(600f, 0f));
        when(enemy.getCollisionRadius()).thenReturn(80f);

        magellan_anomalousOverdriveAI ai = new magellan_anomalousOverdriveAI();
        ai.init(ship, system, flags, engineMock);

        // RUN_QUICKLY must suppress activation even with a close target
        flags.setFlag(AIFlags.RUN_QUICKLY);
        ai.advance(0.5f, null, null, enemy);
        verify(ship, never()).useSystem();

        // RETREAT assignment must also suppress activation
        flags.unsetFlag(AIFlags.RUN_QUICKLY);
        CombatFleetManagerAPI fm = mock(CombatFleetManagerAPI.class);
        CombatTaskManagerAPI tm = mock(CombatTaskManagerAPI.class);
        CombatFleetManagerAPI.AssignmentInfo retreat = mock(CombatFleetManagerAPI.AssignmentInfo.class);
        when(retreat.getType()).thenReturn(CombatAssignmentType.RETREAT);
        when(engineMock.getFleetManager(0)).thenReturn(fm);
        when(fm.getTaskManager(false)).thenReturn(tm);
        when(tm.getAssignmentFor(ship)).thenReturn(retreat);

        ai.advance(0.5f, null, null, enemy);
        verify(ship, never()).useSystem();
    }

    @Test
    public void testDroneStrikeScripts_IsolatePerShipWeaponsAndEngineTargets() {
        java.util.Map<String, Object> engineData = new java.util.HashMap<>();
        when(engineMock.getCustomData()).thenReturn(engineData);

        ShipAPI shipA = mock(ShipAPI.class);
        ShipAPI shipB = mock(ShipAPI.class);
        when(shipA.getCustomData()).thenReturn(new java.util.HashMap<>());
        when(shipB.getCustomData()).thenReturn(new java.util.HashMap<>());
        MutableShipStatsAPI statsA = mock(MutableShipStatsAPI.class);
        MutableShipStatsAPI statsB = mock(MutableShipStatsAPI.class);
        when(statsA.getSystemRangeBonus()).thenReturn(new com.fs.starfarer.api.combat.StatBonus());
        when(statsB.getSystemRangeBonus()).thenReturn(new com.fs.starfarer.api.combat.StatBonus());
        when(shipA.getMutableStats()).thenReturn(statsA);
        when(shipB.getMutableStats()).thenReturn(statsB);

        WeaponAPI wpnA = mock(WeaponAPI.class);
        WeaponAPI wpnB = mock(WeaponAPI.class);
        when(wpnA.getRange()).thenReturn(1200f);
        when(wpnB.getRange()).thenReturn(1800f);
        when(wpnA.getProjectileSpeed()).thenReturn(650f);
        when(wpnB.getProjectileSpeed()).thenReturn(700f);
        when(engineMock.createFakeWeapon(eq(shipA), anyString())).thenReturn(wpnA);
        when(engineMock.createFakeWeapon(eq(shipB), anyString())).thenReturn(wpnB);

        DroneStrikeLevellerStats lev = new DroneStrikeLevellerStats();
        lev.getMaxRange(shipA);
        lev.getMaxRange(shipB);
        lev.getMaxRange(shipA);
        verify(engineMock, times(1)).createFakeWeapon(shipA, "magellan_swarmfighter_missile");
        verify(engineMock, times(1)).createFakeWeapon(shipB, "magellan_swarmfighter_missile");

        ShipAPI target = mock(ShipAPI.class);
        lev.setForceNextTarget(target);
        assertSame(target, lev.getForceNextTarget());

        magellan_MissileDroneStats md = new magellan_MissileDroneStats();
        assertEquals(1200f, md.getMaxRange(shipA), 0.001f);
        assertEquals(650f, md.getMissileSpeed(), 0.001f);
        assertEquals(1800f, md.getMaxRange(shipB), 0.001f);
        assertEquals(700f, md.getMissileSpeed(), 0.001f);
        assertEquals(1200f, md.getMaxRange(shipA), 0.001f);
        verify(engineMock, times(1)).createFakeWeapon(shipA, "magellan_missiledrone_wpn");
        verify(engineMock, times(1)).createFakeWeapon(shipB, "magellan_missiledrone_wpn");

        md.setForceNextTarget(target);
        assertSame(target, md.getForceNextTarget());
    }
}

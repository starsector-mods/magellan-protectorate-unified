package data.scripts.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_TargetingBeamEffectTest {

    private MockedStatic<Global> globalMock;
    private CombatEngineAPI engineMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        engineMock = mock(CombatEngineAPI.class);
        globalMock.when(Global::getCombatEngine).thenReturn(engineMock);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
    }

    @Test
    public void multipleTargetsExpireIndependently() {
        magellan_TargetingBeamEffect effect = new magellan_TargetingBeamEffect();
        ShipAPI source = mock(ShipAPI.class);
        MutableShipStatsAPI sourceStats = mock(MutableShipStatsAPI.class);
        StatBonus flux = mock(StatBonus.class);
        when(source.getMutableStats()).thenReturn(sourceStats);
        when(source.getOwner()).thenReturn(0);
        when(source.isAlive()).thenReturn(true);
        when(engineMock.isEntityInPlay(source)).thenReturn(true);
        when(sourceStats.getEnergyWeaponFluxCostMod()).thenReturn(flux);
        when(sourceStats.getBallisticWeaponFluxCostMod()).thenReturn(flux);
        when(sourceStats.getMissileWeaponFluxCostMod()).thenReturn(flux);
        ShipAPI first = mock(ShipAPI.class);
        ShipAPI second = mock(ShipAPI.class);
        MutableStat firstDamage = mock(MutableStat.class);
        MutableStat secondDamage = mock(MutableStat.class);
        for (ShipAPI target : new ShipAPI[]{first, second}) {
            MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
            MutableStat damage = target == first ? firstDamage : secondDamage;
            when(target.getOwner()).thenReturn(1);
            when(target.isAlive()).thenReturn(true);
            when(target.getMutableStats()).thenReturn(stats);
            when(target.getVelocity()).thenReturn(new org.lwjgl.util.vector.Vector2f());
            when(stats.getHullDamageTakenMult()).thenReturn(damage);
            when(stats.getArmorDamageTakenMult()).thenReturn(damage);
            when(stats.getShieldDamageTakenMult()).thenReturn(damage);
            when(stats.getEmpDamageTakenMult()).thenReturn(damage);
        }
        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getShip()).thenReturn(source);
        when(beam.getSource()).thenReturn(source);
        when(beam.getBrightness()).thenReturn(1f);
        when(beam.getTo()).thenReturn(new org.lwjgl.util.vector.Vector2f());
        when(beam.getDamageTarget()).thenReturn(first, second, second);
        effect.advance(0.1f, engineMock, beam);
        effect.advance(0.1f, engineMock, beam);
        verify(firstDamage, never()).unmodify(anyString());
        when(engineMock.getTotalElapsedTime(false)).thenReturn(1f);
        effect.advance(0.15f, engineMock, weapon);
        effect.advance(0.1f, engineMock, beam);
        when(engineMock.getTotalElapsedTime(false)).thenReturn(2f);
        effect.advance(0.15f, engineMock, weapon);
        verify(firstDamage, atLeastOnce()).unmodify(magellan_TargetingBeamEffect.DEBUFF_ID);
        verify(secondDamage, never()).unmodify(anyString());
        assertSame(second, magellan_TargetingBeamEffect.getPaintedTarget(source));
    }

    @Test
    public void testAdvanceBeam_WhenFiringIntoEmptySpace_DoesNotApplyBuff() {
        magellan_TargetingBeamEffect effect = new magellan_TargetingBeamEffect();
        BeamAPI beam = mock(BeamAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        MutableShipStatsAPI sourceStats = mock(MutableShipStatsAPI.class);

        when(beam.getSource()).thenReturn(source);
        when(beam.getDamageTarget()).thenReturn(null); // firing into void
        when(beam.getBrightness()).thenReturn(1.0f);
        when(source.getMutableStats()).thenReturn(sourceStats);

        effect.advance(0.1f, engineMock, beam);

        assertNull(magellan_TargetingBeamEffect.getPaintedTarget(source));
        assertFalse(magellan_TargetingBeamEffect.isSourceBuffActive(source));
    }

    @Test
    public void testAdvanceBeam_WhenContactingEnemyHullOrShield_AppliesBuffAndDebuff() {
        magellan_TargetingBeamEffect effect = new magellan_TargetingBeamEffect();
        BeamAPI beam = mock(BeamAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI sourceStats = mock(MutableShipStatsAPI.class);
        MutableShipStatsAPI targetStats = mock(MutableShipStatsAPI.class);
        MutableStat damageMult = mock(MutableStat.class);
        StatBonus fluxMod = mock(StatBonus.class);
        MutableStat debuffStat = mock(MutableStat.class);

        when(source.getOwner()).thenReturn(0);
        when(source.isAlive()).thenReturn(true);
        when(source.getMutableStats()).thenReturn(sourceStats);
        when(source.getCustomData()).thenReturn(new java.util.HashMap<>());

        when(target.getOwner()).thenReturn(1);
        when(target.isAlive()).thenReturn(true);
        when(target.getMutableStats()).thenReturn(targetStats);
        when(target.getVelocity()).thenReturn(new org.lwjgl.util.vector.Vector2f(0, 0));
        when(target.getCollisionRadius()).thenReturn(50f);

        when(sourceStats.getEnergyWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getBallisticWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getMissileWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getBeamWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getEnergyWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getBallisticWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getMissileWeaponFluxCostMod()).thenReturn(fluxMod);

        when(targetStats.getHullDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getArmorDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getShieldDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getEmpDamageTakenMult()).thenReturn(debuffStat);

        when(beam.getSource()).thenReturn(source);
        when(beam.getDamageTarget()).thenReturn(target); // hitting enemy shield or hull
        when(beam.getBrightness()).thenReturn(1.0f);
        when(beam.getTo()).thenReturn(new org.lwjgl.util.vector.Vector2f(100, 100));

        effect.advance(0.1f, engineMock, beam);

        assertSame(target, magellan_TargetingBeamEffect.getPaintedTarget(source));
        assertTrue(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        verify(damageMult, never()).modifyPercent(anyString(), anyFloat());
        verify(fluxMod, atLeastOnce()).modifyPercent(eq(magellan_TargetingBeamEffect.BUFF_ID), eq(-5.0f));
        verify(debuffStat, atLeastOnce()).modifyPercent(eq(magellan_TargetingBeamEffect.DEBUFF_ID), eq(5.0f));
    }

    @Test
    public void testAdvanceWeapon_WhenContactLost_UnappliesBuffs() {
        magellan_TargetingBeamEffect effect = new magellan_TargetingBeamEffect();
        WeaponAPI weapon = mock(WeaponAPI.class);
        BeamAPI beam = mock(BeamAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI sourceStats = mock(MutableShipStatsAPI.class);
        MutableShipStatsAPI targetStats = mock(MutableShipStatsAPI.class);
        MutableStat damageMult = mock(MutableStat.class);
        StatBonus fluxMod = mock(StatBonus.class);
        MutableStat debuffStat = mock(MutableStat.class);

        when(weapon.getShip()).thenReturn(source);
        when(source.getOwner()).thenReturn(0);
        when(source.isAlive()).thenReturn(true);
        when(source.getMutableStats()).thenReturn(sourceStats);
        when(source.getCustomData()).thenReturn(new java.util.HashMap<>());

        when(sourceStats.getEnergyWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getBallisticWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getMissileWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getBeamWeaponDamageMult()).thenReturn(damageMult);
        when(sourceStats.getEnergyWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getBallisticWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getMissileWeaponFluxCostMod()).thenReturn(fluxMod);

        // Idle weapon with no prior buff must NOT wastefully call unmodify() every frame
        effect.advance(0.3f, engineMock, weapon);
        assertFalse(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        verify(fluxMod, never()).unmodify(anyString());

        // Paint an enemy target, then let contact expire -> must call unmodify(BUFF_ID)
        when(target.getOwner()).thenReturn(1);
        when(target.isAlive()).thenReturn(true);
        when(target.getMutableStats()).thenReturn(targetStats);
        when(target.getVelocity()).thenReturn(new org.lwjgl.util.vector.Vector2f(0, 0));
        when(targetStats.getHullDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getArmorDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getShieldDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getEmpDamageTakenMult()).thenReturn(debuffStat);
        when(beam.getSource()).thenReturn(source);
        when(beam.getDamageTarget()).thenReturn(target);
        when(beam.getBrightness()).thenReturn(1.0f);
        when(beam.getTo()).thenReturn(new org.lwjgl.util.vector.Vector2f(100, 100));

        effect.advance(0.1f, engineMock, beam);
        assertTrue(magellan_TargetingBeamEffect.isSourceBuffActive(source));

        effect.advance(0.3f, engineMock, weapon);
        assertFalse(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        verify(damageMult, never()).unmodify(anyString());
        verify(fluxMod, atLeastOnce()).unmodify(eq(magellan_TargetingBeamEffect.BUFF_ID));
    }

    @Test
    public void testAdvanceWeapon_MultipleLasersSameFrame_OnlyDecrementsOnce() {
        magellan_TargetingBeamEffect effect1 = new magellan_TargetingBeamEffect();
        magellan_TargetingBeamEffect effect2 = new magellan_TargetingBeamEffect();
        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon1 = mock(WeaponAPI.class);
        WeaponAPI weapon2 = mock(WeaponAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI sourceStats = mock(MutableShipStatsAPI.class);
        MutableShipStatsAPI targetStats = mock(MutableShipStatsAPI.class);
        StatBonus fluxMod = mock(StatBonus.class);
        MutableStat debuffStat = mock(MutableStat.class);

        when(source.getOwner()).thenReturn(0);
        when(source.isAlive()).thenReturn(true);
        when(source.getMutableStats()).thenReturn(sourceStats);
        when(source.getCustomData()).thenReturn(new java.util.HashMap<>());

        when(target.getOwner()).thenReturn(1);
        when(target.isAlive()).thenReturn(true);
        when(target.getMutableStats()).thenReturn(targetStats);
        when(target.getVelocity()).thenReturn(new org.lwjgl.util.vector.Vector2f(0, 0));
        when(target.getCollisionRadius()).thenReturn(50f);

        when(sourceStats.getEnergyWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getBallisticWeaponFluxCostMod()).thenReturn(fluxMod);
        when(sourceStats.getMissileWeaponFluxCostMod()).thenReturn(fluxMod);

        when(targetStats.getHullDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getArmorDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getShieldDamageTakenMult()).thenReturn(debuffStat);
        when(targetStats.getEmpDamageTakenMult()).thenReturn(debuffStat);

        when(weapon1.getShip()).thenReturn(source);
        when(weapon2.getShip()).thenReturn(source);
        when(beam.getSource()).thenReturn(source);
        when(beam.getDamageTarget()).thenReturn(target);
        when(beam.getBrightness()).thenReturn(1.0f);
        when(beam.getTo()).thenReturn(new org.lwjgl.util.vector.Vector2f(100, 100));

        // Paint target (sets duration to 0.25s)
        when(engineMock.getTotalElapsedTime(false)).thenReturn(1.0f);
        effect1.advance(0.1f, engineMock, beam);
        assertTrue(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        assertSame(target, magellan_TargetingBeamEffect.getPaintedTarget(source));

        // Two targeting lasers advance on the same frame (0.15s each -> would expire if decremented twice)
        effect1.advance(0.15f, engineMock, weapon1);
        effect2.advance(0.15f, engineMock, weapon2);

        assertTrue(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        assertSame(target, magellan_TargetingBeamEffect.getPaintedTarget(source));

        // Next frame finishes remaining 0.10s duration
        when(engineMock.getTotalElapsedTime(false)).thenReturn(1.15f);
        effect1.advance(0.15f, engineMock, weapon1);

        assertFalse(magellan_TargetingBeamEffect.isSourceBuffActive(source));
        assertNull(magellan_TargetingBeamEffect.getPaintedTarget(source));
    }
}

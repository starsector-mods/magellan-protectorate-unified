package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import data.hullmods.magellan.TrajectoryAnalyzer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.LinkedHashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_TrajectoryAnalyzerTest {

    private MockedStatic<Global> globalMock;
    private SettingsAPI settingsMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        settingsMock = mock(SettingsAPI.class);
        globalMock.when(Global::getSettings).thenReturn(settingsMock);
        when(settingsMock.getColor(anyString())).thenReturn(Color.WHITE);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
    }

    @Test
    public void testApplyEffectsBeforeShipCreation() {
        TrajectoryAnalyzer analyzer = new TrajectoryAnalyzer();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        StatBonus ballisticRange = mock(StatBonus.class);
        StatBonus energyRange = mock(StatBonus.class);
        StatBonus missileRange = mock(StatBonus.class);
        MutableStat ballisticProjSpeed = mock(MutableStat.class);
        MutableStat energyProjSpeed = mock(MutableStat.class);
        StatBonus turnRate = mock(StatBonus.class);
        MutableStat maxRecoil = mock(MutableStat.class);
        MutableStat recoilPerShot = mock(MutableStat.class);
        MutableStat ballisticRof = mock(MutableStat.class);
        MutableStat energyRof = mock(MutableStat.class);
        MutableStat missileRof = mock(MutableStat.class);

        when(stats.getVariant()).thenReturn(variant);
        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);
        when(stats.getBallisticWeaponRangeBonus()).thenReturn(ballisticRange);
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(energyRange);
        when(stats.getMissileWeaponRangeBonus()).thenReturn(missileRange);
        when(stats.getBallisticProjectileSpeedMult()).thenReturn(ballisticProjSpeed);
        when(stats.getEnergyProjectileSpeedMult()).thenReturn(energyProjSpeed);
        when(stats.getWeaponTurnRateBonus()).thenReturn(turnRate);
        when(stats.getMaxRecoilMult()).thenReturn(maxRecoil);
        when(stats.getRecoilPerShotMult()).thenReturn(recoilPerShot);
        when(stats.getBallisticRoFMult()).thenReturn(ballisticRof);
        when(stats.getEnergyRoFMult()).thenReturn(energyRof);
        when(stats.getMissileRoFMult()).thenReturn(missileRof);

        analyzer.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_trajectory_analyzer");

        verify(ballisticRange).modifyPercent("magellan_trajectory_analyzer", 10.0f);
        verify(energyRange).modifyPercent("magellan_trajectory_analyzer", 10.0f);
        verify(missileRange).modifyPercent("magellan_trajectory_analyzer", 10.0f);
        verify(ballisticProjSpeed).modifyMult("magellan_trajectory_analyzer", 1.15f);
        verify(energyProjSpeed).modifyMult("magellan_trajectory_analyzer", 1.15f);
        verify(turnRate).modifyPercent("magellan_trajectory_analyzer", -20.0f);
        verify(maxRecoil).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(recoilPerShot).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(ballisticRof).modifyMult("magellan_trajectory_analyzer", 0.90f);
        verify(energyRof).modifyMult("magellan_trajectory_analyzer", 0.90f);
        verify(missileRof).modifyMult("magellan_trajectory_analyzer", 0.90f);

        // Test S-Mod: marginal bonus increase + partial malus mitigation (not complete removal)
        smods.add("magellan_trajectory_analyzer");
        analyzer.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_trajectory_analyzer");
        verify(ballisticRange).modifyPercent("magellan_trajectory_analyzer", 13.0f);
        verify(energyRange).modifyPercent("magellan_trajectory_analyzer", 13.0f);
        verify(missileRange).modifyPercent("magellan_trajectory_analyzer", 13.0f);
        verify(ballisticProjSpeed).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(energyProjSpeed).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(turnRate).modifyPercent("magellan_trajectory_analyzer", -12.0f);
        verify(maxRecoil).modifyMult("magellan_trajectory_analyzer", 1.12f);
        verify(recoilPerShot).modifyMult("magellan_trajectory_analyzer", 1.12f);
        verify(ballisticRof).modifyMult("magellan_trajectory_analyzer", 0.94f);
        verify(energyRof).modifyMult("magellan_trajectory_analyzer", 0.94f);
        verify(missileRof).modifyMult("magellan_trajectory_analyzer", 0.94f);
        verify(turnRate, never()).unmodify(anyString());

        assertTrue(analyzer.hasSModEffect());
        assertEquals("+13%", analyzer.getSModDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("+20%", analyzer.getSModDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("-12%", analyzer.getSModDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("+12%", analyzer.getSModDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("-6%", analyzer.getSModDescriptionParam(4, ShipAPI.HullSize.CRUISER));
        assertEquals("10%", analyzer.getDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("15%", analyzer.getDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", analyzer.getDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", analyzer.getDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("10%", analyzer.getDescriptionParam(4, ShipAPI.HullSize.CRUISER));
    }

    @Test
    public void testRangeModifierListener() {
        TrajectoryAnalyzer.CompositeMagellanRangeModifier modifier = new TrajectoryAnalyzer.CompositeMagellanRangeModifier();

        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);

        when(ship.getVariant()).thenReturn(variant);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.COMPOSITE);

        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);

        // Composite weapons receive the range bonus via listener
        float bonus = modifier.getWeaponRangePercentMod(ship, weapon);
        assertEquals(10.0f, bonus, 0.001f);

        smods.add("magellan_trajectory_analyzer");
        float smodBonus = modifier.getWeaponRangePercentMod(ship, weapon);
        assertEquals(13.0f, smodBonus, 0.001f);

        // Ballistic/Energy/Missile weapons return 0 from listener so they do not double-dip MutableShipStatsAPI
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.BALLISTIC);
        assertEquals(0f, modifier.getWeaponRangePercentMod(ship, weapon), 0.001f);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.MISSILE);
        assertEquals(0f, modifier.getWeaponRangePercentMod(ship, weapon), 0.001f);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.DECORATIVE);
        assertEquals(0f, modifier.getWeaponRangePercentMod(ship, weapon), 0.001f);
    }

    @Test
    public void testApplicabilityAndConflicts() {
        TrajectoryAnalyzer analyzer = new TrajectoryAnalyzer();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);

        when(ship.getVariant()).thenReturn(variant);
        when(variant.hasHullMod("tw_modernized_rangefinder")).thenReturn(false);
        when(variant.hasHullMod("vice_adaptive_trajectory_analyzer")).thenReturn(false);

        assertTrue(analyzer.isApplicableToShip(ship));

        when(variant.hasHullMod("tw_modernized_rangefinder")).thenReturn(true);
        assertFalse(analyzer.isApplicableToShip(ship));
        assertNotNull(analyzer.getUnapplicableReason(ship));
    }

    @Test
    public void testTooltipRendering() {
        TrajectoryAnalyzer analyzer = new TrajectoryAnalyzer();
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);
        TooltipMakerAPI text = mock(TooltipMakerAPI.class);
        ShipAPI ship = mock(ShipAPI.class);

        when(tooltip.beginImageWithText(anyString(), anyFloat())).thenReturn(text);

        analyzer.addPostDescriptionSection(tooltip, ShipAPI.HullSize.CRUISER, ship, 400f, false);

        verify(tooltip, atLeastOnce()).addSectionHeading(contains("Magellan Trajectory Analyzer"), any(), any(), any(), anyFloat());
        verify(tooltip, atLeastOnce()).beginImageWithText(anyString(), anyFloat());
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("all weapons"), eq("+10%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("projectile speed"), eq("+15%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("-20%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("+20%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("-10%"));

        assertDoesNotThrow(() -> analyzer.addPostDescriptionSection(null, null, null, 0, false));
    }
}

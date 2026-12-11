package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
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
        StatBonus missileRange = mock(StatBonus.class);
        StatBonus turnRate = mock(StatBonus.class);
        MutableStat maxRecoil = mock(MutableStat.class);
        MutableStat recoilPerShot = mock(MutableStat.class);
        MutableStat missileRof = mock(MutableStat.class);

        when(stats.getVariant()).thenReturn(variant);
        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);
        when(stats.getMissileWeaponRangeBonus()).thenReturn(missileRange);
        when(stats.getWeaponTurnRateBonus()).thenReturn(turnRate);
        when(stats.getMaxRecoilMult()).thenReturn(maxRecoil);
        when(stats.getRecoilPerShotMult()).thenReturn(recoilPerShot);
        when(stats.getMissileRoFMult()).thenReturn(missileRof);

        analyzer.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_trajectory_analyzer");

        verify(missileRange).modifyPercent("magellan_trajectory_analyzer", 10.0f);
        verify(turnRate).modifyPercent("magellan_trajectory_analyzer", -20.0f);
        verify(maxRecoil).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(recoilPerShot).modifyMult("magellan_trajectory_analyzer", 1.20f);
        verify(missileRof).modifyMult("magellan_trajectory_analyzer", 0.85f);

        // Test S-Mod: marginal bonus increase + partial malus mitigation (not complete removal)
        smods.add("magellan_trajectory_analyzer");
        analyzer.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_trajectory_analyzer");
        verify(missileRange).modifyPercent("magellan_trajectory_analyzer", 12.0f);
        verify(turnRate).modifyPercent("magellan_trajectory_analyzer", -12.0f);
        verify(maxRecoil).modifyMult("magellan_trajectory_analyzer", 1.12f);
        verify(recoilPerShot).modifyMult("magellan_trajectory_analyzer", 1.12f);
        verify(missileRof).modifyMult("magellan_trajectory_analyzer", 0.90f);
        verify(turnRate, never()).unmodify(anyString());

        assertTrue(analyzer.hasSModEffect());
        assertEquals("+25%", analyzer.getSModDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("+12%", analyzer.getSModDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("-12%", analyzer.getSModDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("+12%", analyzer.getSModDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("-10%", analyzer.getSModDescriptionParam(4, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", analyzer.getDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("10%", analyzer.getDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", analyzer.getDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", analyzer.getDescriptionParam(4, ShipAPI.HullSize.CRUISER));
        assertEquals("15%", analyzer.getDescriptionParam(5, ShipAPI.HullSize.CRUISER));
    }

    @Test
    public void testRangeModifierListener() {
        TrajectoryAnalyzer.CompositeMagellanRangeModifier modifier = new TrajectoryAnalyzer.CompositeMagellanRangeModifier();

        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);

        when(ship.getVariant()).thenReturn(variant);
        when(weapon.getSpec()).thenReturn(spec);
        when(spec.hasTag("archaic_c")).thenReturn(true);

        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);

        float bonus = modifier.getWeaponRangePercentMod(ship, weapon);
        assertEquals(20.0f, bonus, 0.001f);

        smods.add("magellan_trajectory_analyzer");
        float smodBonus = modifier.getWeaponRangePercentMod(ship, weapon);
        assertEquals(25.0f, smodBonus, 0.001f);

        when(spec.hasTag("archaic_c")).thenReturn(false);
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
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("Archaic Composite (archaic_c)"), eq("+20%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("missile"), eq("+10%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("-20%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("+20%"));
        verify(text, atLeastOnce()).addPara(anyString(), anyFloat(), any(Color.class), eq("-15%"));

        assertDoesNotThrow(() -> analyzer.addPostDescriptionSection(null, null, null, 0, false));
    }
}

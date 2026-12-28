package data.hullmods.magellan;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class YellowtailRefitTest {

    private MockedStatic<Global> globalMock;
    private SettingsAPI settingsMock;
    private ModManagerAPI modManagerMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        settingsMock = mock(SettingsAPI.class);
        modManagerMock = mock(ModManagerAPI.class);

        globalMock.when(Global::getSettings).thenReturn(settingsMock);
        when(settingsMock.getModManager()).thenReturn(modManagerMock);
        when(settingsMock.getString(eq("Hullmod"), anyString())).thenReturn("Test String");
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
        YellowtailRefit refit = new YellowtailRefit();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus armorBonus = mock(StatBonus.class);
        StatBonus hullBonus = mock(StatBonus.class);
        StatBonus peakCr = mock(StatBonus.class);
        StatBonus dpMod = mock(StatBonus.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat suppliesToRecover = mock(MutableStat.class);
        DynamicStatsAPI dynamicStats = mock(DynamicStatsAPI.class);

        when(stats.getArmorBonus()).thenReturn(armorBonus);
        when(stats.getHullBonus()).thenReturn(hullBonus);
        when(stats.getPeakCRDuration()).thenReturn(peakCr);
        when(stats.getDynamic()).thenReturn(dynamicStats);
        when(dynamicStats.getMod(Stats.DEPLOYMENT_POINTS_MOD)).thenReturn(dpMod);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getSuppliesToRecover()).thenReturn(suppliesToRecover);

        refit.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_yellowtailmod");

        // 2 bonuses (unique profile — no Magellan military baseline)
        verify(maxSpeed).modifyFlat("magellan_yellowtailmod", 6.0f);
        verify(dpMod).modifyMult("magellan_yellowtailmod", 0.90f);
        verify(suppliesToRecover).modifyMult("magellan_yellowtailmod", 0.90f);
        // 3 tradeoffs
        verify(armorBonus).modifyPercent("magellan_yellowtailmod", -12.0f);
        verify(hullBonus).modifyPercent("magellan_yellowtailmod", -8.0f);
        verify(peakCr).modifyMult("magellan_yellowtailmod", 0.90f);
        // Confirm military baseline is NOT applied
        verify(stats, never()).getWeaponHealthBonus();
        verify(stats, never()).getEngineHealthBonus();
    }

    @Test
    public void testSpeedByHullSize() {
        YellowtailRefit refit = new YellowtailRefit();

        for (ShipAPI.HullSize size : new ShipAPI.HullSize[]{
                ShipAPI.HullSize.FRIGATE, ShipAPI.HullSize.DESTROYER,
                ShipAPI.HullSize.CRUISER, ShipAPI.HullSize.CAPITAL_SHIP}) {
            MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
            MutableStat maxSpeed = mock(MutableStat.class);
            DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
            when(stats.getMaxSpeed()).thenReturn(maxSpeed);
            when(stats.getDynamic()).thenReturn(dynamic);
            when(dynamic.getMod(Stats.DEPLOYMENT_POINTS_MOD)).thenReturn(mock(StatBonus.class));
            when(stats.getSuppliesToRecover()).thenReturn(mock(MutableStat.class));
            when(stats.getArmorBonus()).thenReturn(mock(StatBonus.class));
            when(stats.getHullBonus()).thenReturn(mock(StatBonus.class));
            when(stats.getPeakCRDuration()).thenReturn(mock(StatBonus.class));

            refit.applyEffectsBeforeShipCreation(size, stats, "magellan_yellowtailmod");
            float expected = size == ShipAPI.HullSize.FRIGATE ? 12.0f
                    : size == ShipAPI.HullSize.DESTROYER ? 9.0f
                    : size == ShipAPI.HullSize.CRUISER ? 6.0f : 3.0f;
            verify(maxSpeed).modifyFlat("magellan_yellowtailmod", expected);
        }
    }

    @Test
    public void testApplyEffectsAfterShipCreation_RemovesIncompatibleMods() {
        YellowtailRefit refit = new YellowtailRefit();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);

        when(ship.getVariant()).thenReturn(variant);

        Set<String> installedMods = new HashSet<>();
        installedMods.add("hardenedshieldemitter");
        installedMods.add("armoredweapons");
        installedMods.add("converted_hangar");
        installedMods.add("magellan_engineering_civ");
        when(variant.getHullMods()).thenReturn(installedMods);

        refit.applyEffectsAfterShipCreation(ship, "magellan_yellowtailmod");

        verify(variant).removeMod("hardenedshieldemitter");
        verify(variant).removeMod("armoredweapons");
        verify(variant, never()).removeMod("converted_hangar");
        verify(variant).removeMod("magellan_engineering_civ");
    }

    @Test
    public void testTooltipGeneration() {
        YellowtailRefit refit = new YellowtailRefit();
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);
        TooltipMakerAPI subText = mock(TooltipMakerAPI.class);

        when(tooltip.beginImageWithText(anyString(), anyFloat())).thenReturn(subText);

        refit.addPostDescriptionSection(tooltip, ShipAPI.HullSize.CRUISER, null, 400f, false);

        verify(tooltip, atLeastOnce()).addSectionHeading(anyString(), any(), any(), any(), anyFloat());
        verify(tooltip, atLeastOnce()).addImageWithText(anyFloat());
    }
}

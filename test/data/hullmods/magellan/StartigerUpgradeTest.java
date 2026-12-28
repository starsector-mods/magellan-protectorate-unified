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
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import data.hullmods.magellan_StartigerUpgrade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class StartigerUpgradeTest {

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
        magellan_StartigerUpgrade upgrade = new magellan_StartigerUpgrade();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus weaponHealth = mock(StatBonus.class);
        StatBonus engineHealth = mock(StatBonus.class);
        StatBonus weaponTurn = mock(StatBonus.class);
        StatBonus dmodMod = mock(StatBonus.class);
        MutableStat heDamageTaken = mock(MutableStat.class);
        MutableStat empDamageTaken = mock(MutableStat.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat accel = mock(MutableStat.class);
        MutableStat decel = mock(MutableStat.class);
        MutableStat turnAccel = mock(MutableStat.class);
        MutableStat maxTurn = mock(MutableStat.class);
        MutableStat sensorProfile = mock(MutableStat.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);

        when(stats.getWeaponHealthBonus()).thenReturn(weaponHealth);
        when(stats.getEngineHealthBonus()).thenReturn(engineHealth);
        when(stats.getWeaponTurnRateBonus()).thenReturn(weaponTurn);
        when(stats.getHighExplosiveDamageTakenMult()).thenReturn(heDamageTaken);
        when(stats.getEmpDamageTakenMult()).thenReturn(empDamageTaken);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getAcceleration()).thenReturn(accel);
        when(stats.getDeceleration()).thenReturn(decel);
        when(stats.getTurnAcceleration()).thenReturn(turnAccel);
        when(stats.getMaxTurnRate()).thenReturn(maxTurn);
        when(stats.getSensorProfile()).thenReturn(sensorProfile);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(Stats.DMOD_ACQUIRE_PROB_MOD)).thenReturn(dmodMod);

        upgrade.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_startigermod");

        // Shared Magellan baseline
        verify(weaponHealth).modifyPercent("magellan_startigermod", 50.0f);
        verify(engineHealth).modifyPercent("magellan_startigermod", 25.0f);
        verify(weaponTurn).modifyMult(eq("magellan_startigermod"), floatThat(v -> Math.abs(v - 0.90f) < 0.001f));
        verify(dmodMod).modifyMult(eq("magellan_startigermod"), floatThat(v -> Math.abs(v - 0.85f) < 0.001f));
        // 2 bonuses
        verify(heDamageTaken).modifyMult("magellan_startigermod", 0.85f);
        verify(empDamageTaken).modifyMult("magellan_startigermod", 0.85f);
        // 3 tradeoffs
        verify(maxSpeed).modifyPercent("magellan_startigermod", -8.0f);
        verify(accel).modifyPercent("magellan_startigermod", -10.0f);
        verify(decel).modifyPercent("magellan_startigermod", -10.0f);
        verify(turnAccel).modifyPercent("magellan_startigermod", -10.0f);
        verify(maxTurn).modifyPercent("magellan_startigermod", -10.0f);
        verify(sensorProfile).modifyPercent("magellan_startigermod", 15.0f);
    }

    @Test
    public void testApplyEffectsAfterShipCreation_RemovesBlockedMods() {
        magellan_StartigerUpgrade upgrade = new magellan_StartigerUpgrade();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        Set<String> hullMods = new HashSet<>();
        hullMods.add("hardenedshieldemitter");
        hullMods.add("armoredweapons");
        hullMods.add("converted_hangar");
        hullMods.add("magellan_engineering_civ");

        when(ship.getVariant()).thenReturn(variant);
        when(variant.getHullMods()).thenReturn(hullMods);

        upgrade.applyEffectsAfterShipCreation(ship, "magellan_startigermod");

        verify(variant).removeMod("hardenedshieldemitter");
        verify(variant).removeMod("armoredweapons");
        verify(variant, never()).removeMod("converted_hangar");
        verify(variant).removeMod("magellan_engineering_civ");
    }

    @Test
    public void testAddPostDescriptionSection() {
        magellan_StartigerUpgrade upgrade = new magellan_StartigerUpgrade();
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);
        TooltipMakerAPI subText = mock(TooltipMakerAPI.class);
        LabelAPI label = mock(LabelAPI.class);

        when(tooltip.addPara(anyString(), any(), anyFloat())).thenReturn(label);
        when(tooltip.addPara(anyString(), anyFloat(), any(Color.class), any(String[].class))).thenReturn(label);
        when(tooltip.beginImageWithText(anyString(), anyFloat())).thenReturn(subText);

        upgrade.addPostDescriptionSection(tooltip, ShipAPI.HullSize.CRUISER, null, 400.0f, false);

        verify(tooltip, atLeastOnce()).addSectionHeading(anyString(), any(Color.class), any(Color.class), any(), anyFloat());
        verify(tooltip, atLeastOnce()).addPara(eq("- High Explosive damage taken reduced by %s."), anyFloat(), any(Color.class), eq(new String[]{"15%"}));
        verify(tooltip, atLeastOnce()).addPara(eq("- EMP damage taken reduced by %s."), anyFloat(), any(Color.class), eq(new String[]{"15%"}));
        verify(tooltip, atLeastOnce()).addPara(eq("- Top speed reduced by %s."), anyFloat(), any(Color.class), eq(new String[]{"8%"}));
        verify(tooltip, atLeastOnce()).addPara(eq("- Maneuverability reduced by %s."), anyFloat(), any(Color.class), eq(new String[]{"10%"}));
        verify(tooltip, atLeastOnce()).addPara(eq("- Sensor profile increased by %s."), anyFloat(), any(Color.class), eq(new String[]{"15%"}));
        verify(tooltip, atLeastOnce()).addImageWithText(anyFloat());
    }
}

package data.hullmods.magellan;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import data.hullmods.magellan_LevellerRefit;
import data.hullmods.magellan_SpartacusReactor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class LevellerHullmodsTest {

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
    public void testLevellerRefit_ApplyEffectsBeforeShipCreation() {
        magellan_LevellerRefit refit = new magellan_LevellerRefit();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);

        StatBonus armorBonus = mock(StatBonus.class);
        MutableStat fluxDissipation = mock(MutableStat.class);
        MutableStat accel = mock(MutableStat.class);
        MutableStat decel = mock(MutableStat.class);
        MutableStat turnAccel = mock(MutableStat.class);
        MutableStat maxTurnRate = mock(MutableStat.class);

        when(stats.getArmorBonus()).thenReturn(armorBonus);
        when(stats.getFluxDissipation()).thenReturn(fluxDissipation);
        when(stats.getAcceleration()).thenReturn(accel);
        when(stats.getDeceleration()).thenReturn(decel);
        when(stats.getTurnAcceleration()).thenReturn(turnAccel);
        when(stats.getMaxTurnRate()).thenReturn(maxTurnRate);

        refit.applyEffectsBeforeShipCreation(ShipAPI.HullSize.DESTROYER, stats, "magellan_levellermod");

        verify(fluxDissipation).modifyFlat("magellan_levellermod", 24.0f);
        verify(accel).modifyPercent("magellan_levellermod", 10.0f);
        verify(decel).modifyPercent("magellan_levellermod", 10.0f);
        verify(turnAccel).modifyPercent("magellan_levellermod", 10.0f);
        verify(maxTurnRate).modifyPercent("magellan_levellermod", 10.0f);
        verify(armorBonus).modifyPercent("magellan_levellermod", -15.0f);
        // Unique profile: no shared weapon HP, no shield dmg mult, no duplicate energy range
        verify(stats, never()).getWeaponHealthBonus();
        verify(stats, never()).getShieldDamageTakenMult();
        verify(stats, never()).getEnergyWeaponRangeBonus();

        assertDoesNotThrow(() -> refit.applyEffectsBeforeShipCreation(null, stats, "magellan_levellermod_null"));
    }

    @Test
    public void testLevellerRefit_RemovesIncompatibleMods() {
        magellan_LevellerRefit refit = new magellan_LevellerRefit();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(ship.getVariant()).thenReturn(variant);

        Set<String> installed = new HashSet<>();
        installed.add("hardenedshieldemitter");
        installed.add("armoredweapons");
        installed.add("converted_hangar");
        installed.add("magellan_engineering_civ");
        when(variant.getHullMods()).thenReturn(installed);

        refit.applyEffectsAfterShipCreation(ship, "magellan_levellermod");

        verify(variant).removeMod("hardenedshieldemitter");
        verify(variant).removeMod("armoredweapons");
        verify(variant, never()).removeMod("converted_hangar");
        verify(variant).removeMod("magellan_engineering_civ");
    }

    @Test
    public void testSpartacusReactor_ApplyEffectsBeforeShipCreation() {
        magellan_SpartacusReactor reactor = new magellan_SpartacusReactor();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamicStats = mock(DynamicStatsAPI.class);
        MutableStat replRate = mock(MutableStat.class);
        StatBonus energyRange = mock(StatBonus.class);
        StatBonus overloadTime = mock(StatBonus.class);
        MutableStat sensorProfile = mock(MutableStat.class);

        when(stats.getDynamic()).thenReturn(dynamicStats);
        when(dynamicStats.getStat(Stats.REPLACEMENT_RATE_DECREASE_MULT)).thenReturn(replRate);
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(energyRange);
        when(stats.getOverloadTimeMod()).thenReturn(overloadTime);
        when(stats.getSensorProfile()).thenReturn(sensorProfile);

        reactor.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_spartacusreactor");

        verify(energyRange).modifyFlat("magellan_spartacusreactor", 75.0f);
        verify(replRate).modifyMult("magellan_spartacusreactor", 0.85f);
        verify(overloadTime).modifyMult("magellan_spartacusreactor", 1.15f);
        verify(sensorProfile).modifyPercent("magellan_spartacusreactor", 20.0f);
        assertFalse(reactor.affectsOPCosts());
    }

    @Test
    public void testSpartacusReactor_RemovesIncompatibleMods() {
        magellan_SpartacusReactor reactor = new magellan_SpartacusReactor();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(ship.getVariant()).thenReturn(variant);

        Set<String> installed = new HashSet<>();
        installed.add("expanded_deck_crew");
        installed.add("fluxbreakers");
        installed.add("magellan_engineering_civ");
        when(variant.getHullMods()).thenReturn(installed);

        reactor.applyEffectsAfterShipCreation(ship, "magellan_spartacusreactor");

        verify(variant).removeMod("expanded_deck_crew");
        verify(variant).removeMod("fluxbreakers");
        verify(variant).removeMod("magellan_engineering_civ");
    }

    @Test
    public void testSpartacusReactor_TooltipRendersCryofluxRange() {
        magellan_SpartacusReactor reactor = new magellan_SpartacusReactor();
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class, RETURNS_DEEP_STUBS);

        reactor.addPostDescriptionSection(tooltip, ShipAPI.HullSize.DESTROYER, null, 400f, false);
        verify(tooltip, atLeastOnce()).addPara(anyString(), anyFloat(), (Color) any(), eq(new String[]{"75su"}));
    }

    @Test
    public void testAllLevellerHullsHaveBothBuiltInMods() throws Exception {
        List<String> levellerFiles = List.of(
                "data/hulls/skins/magellan_linefrigate_leveller.skin",
                "data/hulls/skins/magellan_patroldestroyer_leveller.skin",
                "data/hulls/skins/magellan_supportdestroyer_leveller.skin",
                "data/hulls/skins/magellan_skipjack_leveller.skin",
                "data/hulls/skins/magellan_skipjack_leveller_generic.skin",
                "data/hulls/magellan_carrier_leveller.ship",
                "data/hulls/magellan_lev_dronefrig.ship",
                "data/hulls/magellan_lev_lancefrig.ship",
                "data/hulls/magellan_corvette_strikecraft_leveller.ship"
        );

        Pattern builtInModsPattern = Pattern.compile("\"builtInMods\"\\s*:\\s*\\[([^\\]]*)\\]", Pattern.DOTALL);

        for (String filePath : levellerFiles) {
            File f = new File(filePath);
            assertTrue(f.exists(), "File must exist: " + filePath);
            String content = Files.readString(f.toPath());
            Matcher matcher = builtInModsPattern.matcher(content);
            assertTrue(matcher.find(), "builtInMods block must be found in " + filePath);
            String block = matcher.group(1);
            assertTrue(block.contains("magellan_levellermod"),
                    filePath + " missing magellan_levellermod in builtInMods: " + block);
            assertTrue(block.contains("magellan_spartacusreactor"),
                    filePath + " missing magellan_spartacusreactor in builtInMods: " + block);
        }
    }
}

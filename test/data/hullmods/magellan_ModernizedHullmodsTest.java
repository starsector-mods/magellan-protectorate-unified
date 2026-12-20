package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.FighterLaunchBayAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_ModernizedHullmodsTest {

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
        when(settingsMock.getString(eq("Hullmod"), anyString())).thenReturn("Test Description");
        when(settingsMock.getColor(anyString())).thenReturn(Color.WHITE);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testContraMod_DeprecatedAndInapplicable() {
        magellan_contraMod mod = new magellan_contraMod();
        assertFalse(mod.isApplicableToShip(null));
        assertNotNull(mod.getUnapplicableReason(null));
    }

    @Test
    public void testFighterMod_AppliesStrikeCatapultEffects() {
        magellan_Fighter mod = new magellan_Fighter();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat recoveryStat = mock(MutableStat.class);
        MutableStat crewLossStat = mock(MutableStat.class);
        MutableStat refitStat = mock(MutableStat.class);
        StatBonus hullBonus = mock(StatBonus.class);
        MutableStat fluxCapacity = mock(MutableStat.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);

        when(stats.getDynamic()).thenReturn(dynamic);
        when(stats.getVariant()).thenReturn(variant);
        when(stats.getHullBonus()).thenReturn(hullBonus);
        when(stats.getFluxCapacity()).thenReturn(fluxCapacity);
        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);
        when(dynamic.getStat(com.fs.starfarer.api.impl.campaign.ids.Stats.REPLACEMENT_RATE_INCREASE_MULT)).thenReturn(recoveryStat);
        when(dynamic.getStat(com.fs.starfarer.api.impl.campaign.ids.Stats.FIGHTER_CREW_LOSS_MULT)).thenReturn(crewLossStat);
        when(stats.getFighterRefitTimeMult()).thenReturn(refitStat);

        // Base: 2 bonuses (-20% refit, +20% recovery) and 3 maluses (-8% hull, -8% flux cap, +20% crew loss)
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_fighter_mod");
        verify(refitStat).modifyMult("magellan_fighter_mod", 0.80f);
        verify(recoveryStat).modifyPercent("magellan_fighter_mod", 20.0f);
        verify(hullBonus).modifyPercent("magellan_fighter_mod", -8.0f);
        verify(fluxCapacity).modifyMult("magellan_fighter_mod", 0.92f);
        verify(crewLossStat).modifyPercent("magellan_fighter_mod", 20.0f);

        // S-Mod: marginal bonus increase (-24% refit, +25% recovery) + partial malus mitigation (-5% hull, -5% flux cap, +12% crew loss)
        smods.add("magellan_fighter_mod");
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_fighter_mod");
        verify(refitStat).modifyMult("magellan_fighter_mod", 0.76f);
        verify(recoveryStat).modifyPercent("magellan_fighter_mod", 25.0f);
        verify(hullBonus).modifyPercent("magellan_fighter_mod", -5.0f);
        verify(fluxCapacity).modifyMult("magellan_fighter_mod", 0.95f);
        verify(crewLossStat).modifyPercent("magellan_fighter_mod", 12.0f);
        verify(hullBonus, never()).unmodify(anyString());

        // Test hover / in-game description params
        assertEquals("20%", mod.getDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", mod.getDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("8%", mod.getDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("8%", mod.getDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("20%", mod.getDescriptionParam(4, ShipAPI.HullSize.CRUISER));
        assertEquals("-24%", mod.getSModDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("+25%", mod.getSModDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("-5%", mod.getSModDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("-5%", mod.getSModDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("+12%", mod.getSModDescriptionParam(4, ShipAPI.HullSize.CRUISER));
    }

    @Test
    public void testDefenseMod_AppliesAblativeBulwarkEffects() {
        magellan_Defense mod = new magellan_Defense();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus armorBonus = mock(StatBonus.class);
        MutableStat heTaken = mock(MutableStat.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat accel = mock(MutableStat.class);
        MutableStat decel = mock(MutableStat.class);
        MutableStat turnAccel = mock(MutableStat.class);
        MutableStat maxTurn = mock(MutableStat.class);
        MutableStat dissipation = mock(MutableStat.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);

        when(stats.getVariant()).thenReturn(variant);
        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);
        when(stats.getArmorBonus()).thenReturn(armorBonus);
        when(stats.getHighExplosiveDamageTakenMult()).thenReturn(heTaken);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getAcceleration()).thenReturn(accel);
        when(stats.getDeceleration()).thenReturn(decel);
        when(stats.getTurnAcceleration()).thenReturn(turnAccel);
        when(stats.getMaxTurnRate()).thenReturn(maxTurn);
        when(stats.getFluxDissipation()).thenReturn(dissipation);

        // Base: 2 bonuses (+18% armor, -18% HE taken) and 3 maluses (-8% speed, -12% maneuver, -8% dissipation)
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_defense_mod");
        verify(armorBonus).modifyPercent("magellan_defense_mod", 18.0f);
        verify(heTaken).modifyMult("magellan_defense_mod", 0.82f);
        verify(maxSpeed).modifyPercent("magellan_defense_mod", -8.0f);
        verify(accel).modifyPercent("magellan_defense_mod", -12.0f);
        verify(decel).modifyPercent("magellan_defense_mod", -12.0f);
        verify(turnAccel).modifyPercent("magellan_defense_mod", -12.0f);
        verify(maxTurn).modifyPercent("magellan_defense_mod", -12.0f);
        verify(dissipation).modifyMult("magellan_defense_mod", 0.92f);

        // S-Mod: marginal bonus increase (+22% armor, -22% HE) + partial malus mitigation (-5% speed, -8% maneuver, -5% dissipation)
        smods.add("magellan_defense_mod");
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_defense_mod");
        verify(armorBonus).modifyPercent("magellan_defense_mod", 22.0f);
        verify(heTaken).modifyMult("magellan_defense_mod", 0.78f);
        verify(maxSpeed).modifyPercent("magellan_defense_mod", -5.0f);
        verify(accel).modifyPercent("magellan_defense_mod", -8.0f);
        verify(dissipation).modifyMult("magellan_defense_mod", 0.95f);
        verify(maxSpeed, never()).unmodify(anyString());

        // Test hover / in-game description params
        assertEquals("18%", mod.getDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("18%", mod.getDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("8%", mod.getDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("12%", mod.getDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("8%", mod.getDescriptionParam(4, ShipAPI.HullSize.CRUISER));
        assertEquals("+22%", mod.getSModDescriptionParam(0, ShipAPI.HullSize.CRUISER));
        assertEquals("-22%", mod.getSModDescriptionParam(1, ShipAPI.HullSize.CRUISER));
        assertEquals("-5%", mod.getSModDescriptionParam(2, ShipAPI.HullSize.CRUISER));
        assertEquals("-8%", mod.getSModDescriptionParam(3, ShipAPI.HullSize.CRUISER));
        assertEquals("-5%", mod.getSModDescriptionParam(4, ShipAPI.HullSize.CRUISER));
    }

    @Test
    public void testMovementMod_ApplyHighTorqueEffects() {
        magellan_Movement mod = new magellan_Movement();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat shipTurn = mock(MutableStat.class);
        MutableStat turnAccel = mock(MutableStat.class);
        StatBonus peakCR = mock(StatBonus.class);
        StatBonus crLoss = mock(StatBonus.class);
        MutableStat engineDamage = mock(MutableStat.class);

        when(stats.getVariant()).thenReturn(variant);
        LinkedHashSet<String> smods = new LinkedHashSet<>();
        when(variant.getSMods()).thenReturn(smods);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getMaxTurnRate()).thenReturn(shipTurn);
        when(stats.getTurnAcceleration()).thenReturn(turnAccel);
        when(stats.getPeakCRDuration()).thenReturn(peakCR);
        when(stats.getCRLossPerSecondPercent()).thenReturn(crLoss);
        when(stats.getEngineDamageTakenMult()).thenReturn(engineDamage);

        // Base: 2 bonuses (+15 su Frigate speed, +35% turn rate/accel) and 3 maluses (-12% PPT, +15% CR loss, +30% engine dmg)
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, stats, "magellan_movement_mod");
        verify(maxSpeed).modifyFlat("magellan_movement_mod", 15.0f);
        verify(shipTurn).modifyPercent("magellan_movement_mod", 35.0f);
        verify(turnAccel).modifyPercent("magellan_movement_mod", 35.0f);
        verify(peakCR).modifyMult("magellan_movement_mod", 0.88f);
        verify(crLoss).modifyPercent("magellan_movement_mod", 15.0f);
        verify(engineDamage).modifyMult("magellan_movement_mod", 1.30f);

        // S-Mod: marginal bonus increase (+18 su Frigate speed, +42% turn rate/accel) + partial malus mitigation (-8% PPT, +10% CR loss, +18% engine dmg)
        smods.add("magellan_movement_mod");
        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, stats, "magellan_movement_mod");
        verify(maxSpeed).modifyFlat("magellan_movement_mod", 18.0f);
        verify(shipTurn).modifyPercent("magellan_movement_mod", 42.0f);
        verify(turnAccel).modifyPercent("magellan_movement_mod", 42.0f);
        verify(peakCR).modifyMult("magellan_movement_mod", 0.92f);
        verify(crLoss).modifyPercent("magellan_movement_mod", 10.0f);
        verify(engineDamage).modifyMult("magellan_movement_mod", 1.18f);
        verify(peakCR, never()).unmodify(anyString());
        verify(crLoss, never()).unmodify(anyString());

        // Test hover / in-game description params
        assertEquals("+15 su", mod.getDescriptionParam(0, ShipAPI.HullSize.FRIGATE));
        assertEquals("35%", mod.getDescriptionParam(1, ShipAPI.HullSize.FRIGATE));
        assertEquals("12%", mod.getDescriptionParam(2, ShipAPI.HullSize.FRIGATE));
        assertEquals("15%", mod.getDescriptionParam(3, ShipAPI.HullSize.FRIGATE));
        assertEquals("30%", mod.getDescriptionParam(4, ShipAPI.HullSize.FRIGATE));
        assertEquals("+18 su", mod.getSModDescriptionParam(0, ShipAPI.HullSize.FRIGATE));
        assertEquals("+42%", mod.getSModDescriptionParam(1, ShipAPI.HullSize.FRIGATE));
        assertEquals("-8%", mod.getSModDescriptionParam(2, ShipAPI.HullSize.FRIGATE));
        assertEquals("+10%", mod.getSModDescriptionParam(3, ShipAPI.HullSize.FRIGATE));
        assertEquals("+18%", mod.getSModDescriptionParam(4, ShipAPI.HullSize.FRIGATE));
    }

    @Test
    public void testTMCAssaultSpec_ApplyEffects() {
        magellan_TMCAssaultSpec mod = new magellan_TMCAssaultSpec();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat rof = mock(MutableStat.class);
        MutableStat regen = mock(MutableStat.class);
        MutableStat projSpeed = mock(MutableStat.class);
        StatBonus bFlux = mock(StatBonus.class);
        StatBonus eFlux = mock(StatBonus.class);

        when(stats.getBallisticRoFMult()).thenReturn(rof);
        when(stats.getBallisticAmmoRegenMult()).thenReturn(regen);
        when(stats.getBallisticProjectileSpeedMult()).thenReturn(projSpeed);
        when(stats.getBallisticWeaponFluxCostMod()).thenReturn(bFlux);
        when(stats.getEnergyWeaponFluxCostMod()).thenReturn(eFlux);

        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, stats, "magellan_yellowtail_assault");
        verify(rof).modifyMult("magellan_yellowtail_assault", 1.10f);
        verify(projSpeed).modifyMult("magellan_yellowtail_assault", 1.15f);
        verify(bFlux).modifyMult("magellan_yellowtail_assault", 0.90f);
    }

    @Test
    public void testSmugglerAndMarauderAndRusalkaMods() {
        magellan_smugglerMod smuggler = new magellan_smugglerMod();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus weaponHealth = mock(StatBonus.class);
        StatBonus engineHealth = mock(StatBonus.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus dmodProb = mock(StatBonus.class);
        MutableStat recoil = mock(MutableStat.class);
        MutableStat ventRate = mock(MutableStat.class);
        MutableStat maxSpeed = mock(MutableStat.class);
        MutableStat supplies = mock(MutableStat.class);

        when(stats.getWeaponHealthBonus()).thenReturn(weaponHealth);
        when(stats.getEngineHealthBonus()).thenReturn(engineHealth);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(anyString())).thenReturn(dmodProb);
        when(stats.getMaxRecoilMult()).thenReturn(recoil);
        when(stats.getRecoilPerShotMult()).thenReturn(recoil);
        when(stats.getRecoilDecayMult()).thenReturn(recoil);
        when(stats.getVentRateMult()).thenReturn(ventRate);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        when(stats.getSuppliesPerMonth()).thenReturn(supplies);

        smuggler.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_smugglerMod");
        verify(weaponHealth).modifyPercent("magellan_smugglerMod", 50f);
        verify(engineHealth).modifyPercent("magellan_smugglerMod", 25f);
        verify(maxSpeed).modifyFlat("magellan_smugglerMod", 6f);
        verify(ventRate).modifyPercent("magellan_smugglerMod", 10f);
        verify(supplies).modifyMult("magellan_smugglerMod", 1.20f);

        magellan_marauderMod marauder = new magellan_marauderMod();
        StatBonus turnRate = mock(StatBonus.class);
        StatBonus coordNav = mock(StatBonus.class);
        when(stats.getWeaponTurnRateBonus()).thenReturn(turnRate);
        when(dynamic.getStat(anyString())).thenReturn(mock(MutableStat.class));
        when(dynamic.getMod(anyString())).thenReturn(coordNav);

        marauder.applyEffectsBeforeShipCreation(ShipAPI.HullSize.DESTROYER, stats, "magellan_marauderMod");
        verify(weaponHealth).modifyPercent("magellan_marauderMod", 50f);
        verify(turnRate).modifyMult("magellan_marauderMod", 0.9f);
        verify(maxSpeed).modifyFlat("magellan_marauderMod", 9f);

        magellan_rusalkaMod rusalka = new magellan_rusalkaMod();
        MutableStat empTaken = mock(MutableStat.class);
        MutableStat zeroFlux = mock(MutableStat.class);
        StatBonus hullBonus = mock(StatBonus.class);
        StatBonus armorBonus = mock(StatBonus.class);
        StatBonus energyRange = mock(StatBonus.class);
        StatBonus ballisticRange = mock(StatBonus.class);
        StatBonus missileRange = mock(StatBonus.class);
        MutableStat energyDmg = mock(MutableStat.class);
        MutableStat ballisticDmg = mock(MutableStat.class);
        MutableStat missileDmg = mock(MutableStat.class);
        MutableStat accel = mock(MutableStat.class);
        MutableStat sensorProfile = mock(MutableStat.class);

        when(stats.getEmpDamageTakenMult()).thenReturn(empTaken);
        when(stats.getZeroFluxSpeedBoost()).thenReturn(zeroFlux);
        when(stats.getHullBonus()).thenReturn(hullBonus);
        when(stats.getArmorBonus()).thenReturn(armorBonus);
        when(stats.getShieldDamageTakenMult()).thenReturn(mock(MutableStat.class));
        when(stats.getSensorProfile()).thenReturn(sensorProfile);
        when(stats.getBallisticWeaponRangeBonus()).thenReturn(ballisticRange);
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(energyRange);
        when(stats.getMissileWeaponRangeBonus()).thenReturn(missileRange);
        when(stats.getBallisticWeaponDamageMult()).thenReturn(ballisticDmg);
        when(stats.getEnergyWeaponDamageMult()).thenReturn(energyDmg);
        when(stats.getMissileWeaponDamageMult()).thenReturn(missileDmg);
        when(stats.getAcceleration()).thenReturn(accel);
        when(stats.getDeceleration()).thenReturn(accel);
        when(stats.getTurnAcceleration()).thenReturn(accel);
        when(stats.getMaxTurnRate()).thenReturn(accel);

        rusalka.applyEffectsBeforeShipCreation(ShipAPI.HullSize.DESTROYER, stats, "magellan_rusalkaMod");
        verify(empTaken).modifyPercent("magellan_rusalkaMod", 25f);
        verify(zeroFlux).modifyMult("magellan_rusalkaMod", 0f);
        verify(hullBonus).modifyPercent("magellan_rusalkaMod", -15f);
        verify(armorBonus).modifyPercent("magellan_rusalkaMod", -10f);
        verify(sensorProfile).modifyPercent("magellan_rusalkaMod", 50f);
        verify(ballisticRange).modifyFlat("magellan_rusalkaMod", -100f);
        verify(energyRange).modifyFlat("magellan_rusalkaMod", -100f);
        verify(missileRange).modifyFlat("magellan_rusalkaMod", -100f);
        verify(ballisticDmg).modifyPercent("magellan_rusalkaMod", 5f);
        verify(energyDmg).modifyPercent("magellan_rusalkaMod", 5f);
        verify(missileDmg).modifyPercent("magellan_rusalkaMod", 5f);
        verify(accel, times(4)).modifyPercent("magellan_rusalkaMod", 15f);
        verify(maxSpeed).modifyFlat("magellan_rusalkaMod", 12f);
    }

    @Test
    public void testRusalkaMod_BlocksIncompatibleHullmods() {
        magellan_rusalkaMod rusalka = new magellan_rusalkaMod();
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(ship.getVariant()).thenReturn(variant);

        java.util.Collection<String> mods = new java.util.ArrayList<>(java.util.Arrays.asList(
                "fluxdistributor", "fluxcoil", "fluxbreakers", "safetyoverrides", "targetingunit"
        ));
        when(variant.getHullMods()).thenReturn(mods);

        rusalka.applyEffectsAfterShipCreation(ship, "magellan_rusalkaMod");

        verify(variant).removeMod("fluxdistributor");
        verify(variant).removeMod("fluxcoil");
        verify(variant).removeMod("fluxbreakers");
        verify(variant).removeMod("safetyoverrides");
        verify(variant).removeMod("targetingunit");
    }

    @Test
    public void testRusalkaMod_ApplicableOnlyToRusalka() {
        magellan_rusalkaMod rusalka = new magellan_rusalkaMod();
        ShipAPI ship = mock(ShipAPI.class);
        ShipHullSpecAPI spec = mock(ShipHullSpecAPI.class);
        when(ship.getHullSpec()).thenReturn(spec);

        when(spec.getHullId()).thenReturn("magellan_fastdestroyer_leveller_mod");
        assertTrue(rusalka.isApplicableToShip(ship));

        when(spec.getHullId()).thenReturn("magellan_fastdestroyer");
        assertFalse(rusalka.isApplicableToShip(ship));
    }

    @Test
    public void testClassicDesign_ApplyEffects() {
        magellan_ClassicDesign mod = new magellan_ClassicDesign();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus bRange = mock(StatBonus.class);
        StatBonus eRange = mock(StatBonus.class);
        StatBonus engineHealth = mock(StatBonus.class);
        MutableStat critMalfunction = mock(MutableStat.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        MutableStat decayMult = mock(MutableStat.class);
        StatBonus extraSMods = mock(StatBonus.class);
        StatBonus recoveryMod = mock(StatBonus.class);

        when(stats.getBallisticWeaponRangeBonus()).thenReturn(bRange);
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(eRange);
        when(stats.getEngineHealthBonus()).thenReturn(engineHealth);
        when(stats.getCriticalMalfunctionChance()).thenReturn(critMalfunction);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getStat("replacement_rate_decrease_mult")).thenReturn(decayMult);
        when(dynamic.getMod("max_permanent_hullmods_mod")).thenReturn(extraSMods);
        when(dynamic.getMod("individual_ship_recovery_mod")).thenReturn(recoveryMod);

        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, stats, "magellan_classicdesign");
        verify(bRange).modifyPercent("magellan_classicdesign", 15.0f);
        verify(eRange).modifyPercent("magellan_classicdesign", 15.0f);
        verify(decayMult).modifyMult("magellan_classicdesign", 0.85f);
        verify(engineHealth).modifyPercent("magellan_classicdesign", 50.0f);
        verify(critMalfunction).modifyMult(eq("magellan_classicdesign"), floatThat(v -> Math.abs(v - 0.80f) < 0.001f));
        verify(extraSMods).modifyFlat("magellan_classicdesign", 1.0f);
        verify(recoveryMod).modifyFlat("magellan_classicdesign", 1000.0f);
    }

    @Test
    public void testTMCDefenseSpec_ApplyEffects() {
        magellan_TMCDefenseSpec mod = new magellan_TMCDefenseSpec();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat missileDmg = mock(MutableStat.class);
        MutableStat fighterDmg = mock(MutableStat.class);
        MutableStat aimAcc = mock(MutableStat.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus flareIgnore = mock(StatBonus.class);

        when(stats.getDamageToMissiles()).thenReturn(missileDmg);
        when(stats.getDamageToFighters()).thenReturn(fighterDmg);
        when(stats.getAutofireAimAccuracy()).thenReturn(aimAcc);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod("pd_ignores_flares")).thenReturn(flareIgnore);

        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, stats, "magellan_yellowtail_defense");
        verify(missileDmg).modifyPercent("magellan_yellowtail_defense", 25.0f);
        verify(fighterDmg).modifyPercent("magellan_yellowtail_defense", 25.0f);
        verify(aimAcc).modifyFlat("magellan_yellowtail_defense", 0.5f);
        verify(flareIgnore).modifyFlat("magellan_yellowtail_defense", 1.0f);
    }

    @Test
    public void testTMCBeamSpec_ApplyEffects() {
        magellan_TMCBeamSpec mod = new magellan_TMCBeamSpec();
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat capDmg = mock(MutableStat.class);
        MutableStat cruiserDmg = mock(MutableStat.class);
        StatBonus beamRange = mock(StatBonus.class);
        MutableStat speed = mock(MutableStat.class);
        MutableStat zeroFlux = mock(MutableStat.class);

        when(stats.getDamageToCapital()).thenReturn(capDmg);
        when(stats.getDamageToCruisers()).thenReturn(cruiserDmg);
        when(stats.getBeamWeaponRangeBonus()).thenReturn(beamRange);
        when(stats.getMaxSpeed()).thenReturn(speed);
        when(stats.getZeroFluxSpeedBoost()).thenReturn(zeroFlux);

        mod.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, stats, "magellan_yellowtail_beam");
        verify(capDmg).modifyPercent("magellan_yellowtail_beam", 12.0f);
        verify(cruiserDmg).modifyPercent("magellan_yellowtail_beam", 6.0f);
        verify(beamRange).modifyPercent("magellan_yellowtail_beam", -15.0f);
        verify(speed).modifyFlat("magellan_yellowtail_beam", -50.0f);
        verify(zeroFlux).modifyFlat("magellan_yellowtail_beam", 50.0f);
    }

    @Test
    public void testRemainingBuiltInFactionHullmods_RebalancedStats() {
        // 1. magellan_Engineering
        magellan_Engineering eng = new magellan_Engineering();
        MutableShipStatsAPI engStats = mock(MutableShipStatsAPI.class);
        StatBonus engWep = mock(StatBonus.class);
        StatBonus engEng = mock(StatBonus.class);
        StatBonus engTurn = mock(StatBonus.class);
        DynamicStatsAPI engDyn = mock(DynamicStatsAPI.class);
        StatBonus engDmod = mock(StatBonus.class);
        when(engStats.getWeaponHealthBonus()).thenReturn(engWep);
        when(engStats.getEngineHealthBonus()).thenReturn(engEng);
        when(engStats.getWeaponTurnRateBonus()).thenReturn(engTurn);
        when(engStats.getDynamic()).thenReturn(engDyn);
        when(engDyn.getMod("dmod_acquire_prob_mod")).thenReturn(engDmod);
        eng.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, engStats, "magellan_engineering");
        verify(engWep).modifyPercent("magellan_engineering", 50.0f);
        verify(engEng).modifyPercent("magellan_engineering", 25.0f);
        verify(engTurn).modifyMult("magellan_engineering", 0.9f);
        verify(engDmod).modifyMult(eq("magellan_engineering"), floatThat(v -> Math.abs(v - 0.85f) < 0.001f));

        // 2. magellan_DemilitarizedRefit
        magellan_DemilitarizedRefit civ = new magellan_DemilitarizedRefit();
        MutableShipStatsAPI civStats = mock(MutableShipStatsAPI.class);
        StatBonus civWep = mock(StatBonus.class);
        StatBonus civEng = mock(StatBonus.class);
        DynamicStatsAPI civDyn = mock(DynamicStatsAPI.class);
        StatBonus civDmod = mock(StatBonus.class);
        MutableStat civProf = mock(MutableStat.class);
        MutableStat civStr = mock(MutableStat.class);
        StatBonus civCrew = mock(StatBonus.class);
        MutableStat civSup = mock(MutableStat.class);
        StatBonus civFuel = mock(StatBonus.class);
        when(civStats.getWeaponHealthBonus()).thenReturn(civWep);
        when(civStats.getEngineHealthBonus()).thenReturn(civEng);
        when(civStats.getDynamic()).thenReturn(civDyn);
        when(civDyn.getMod("dmod_acquire_prob_mod")).thenReturn(civDmod);
        when(civStats.getSensorProfile()).thenReturn(civProf);
        when(civStats.getSensorStrength()).thenReturn(civStr);
        when(civStats.getMinCrewMod()).thenReturn(civCrew);
        when(civStats.getSuppliesPerMonth()).thenReturn(civSup);
        when(civStats.getFuelUseMod()).thenReturn(civFuel);
        civ.applyEffectsBeforeShipCreation(ShipAPI.HullSize.DESTROYER, civStats, "magellan_engineering_civ");
        verify(civWep).modifyPercent("magellan_engineering_civ", 25.0f);
        verify(civEng).modifyPercent("magellan_engineering_civ", 25.0f);
        verify(civDmod).modifyMult(eq("magellan_engineering_civ"), floatThat(v -> Math.abs(v - 0.85f) < 0.001f));
        verify(civProf).modifyPercent("magellan_engineering_civ", 35.0f);
        verify(civStr).modifyMult(eq("magellan_engineering_civ"), floatThat(v -> Math.abs(v - 0.80f) < 0.001f));
        verify(civCrew).modifyMult("magellan_engineering_civ", 0.9f);
        verify(civSup).modifyMult("magellan_engineering_civ", 0.9f);
        verify(civFuel).modifyMult("magellan_engineering_civ", 0.9f);

        // 3. magellan_HerdRefit
        magellan_HerdRefit herd = new magellan_HerdRefit();
        MutableShipStatsAPI herdStats = mock(MutableShipStatsAPI.class);
        StatBonus herdWep = mock(StatBonus.class);
        StatBonus herdArmor = mock(StatBonus.class);
        StatBonus herdTurn = mock(StatBonus.class);
        DynamicStatsAPI herdDyn = mock(DynamicStatsAPI.class);
        StatBonus herdDmod = mock(StatBonus.class);
        MutableStat herdSpeed = mock(MutableStat.class);
        MutableStat herdAccel = mock(MutableStat.class);
        MutableStat herdDecel = mock(MutableStat.class);
        MutableStat herdEngDmg = mock(MutableStat.class);
        when(herdStats.getWeaponHealthBonus()).thenReturn(herdWep);
        when(herdStats.getArmorBonus()).thenReturn(herdArmor);
        when(herdStats.getWeaponTurnRateBonus()).thenReturn(herdTurn);
        when(herdStats.getDynamic()).thenReturn(herdDyn);
        when(herdDyn.getMod("dmod_acquire_prob_mod")).thenReturn(herdDmod);
        when(herdStats.getMaxSpeed()).thenReturn(herdSpeed);
        when(herdStats.getAcceleration()).thenReturn(herdAccel);
        when(herdStats.getDeceleration()).thenReturn(herdDecel);
        when(herdStats.getEngineDamageTakenMult()).thenReturn(herdEngDmg);
        herd.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, herdStats, "magellan_herdmod");
        verify(herdWep).modifyPercent("magellan_herdmod", 50.0f);
        verify(herdArmor).modifyPercent("magellan_herdmod", 5.0f);
        verify(herdTurn).modifyMult(eq("magellan_herdmod"), floatThat(v -> Math.abs(v - 0.85f) < 0.001f));
        verify(herdDmod).modifyMult(eq("magellan_herdmod"), floatThat(v -> Math.abs(v - 0.80f) < 0.001f));
        verify(herdSpeed).modifyFlat("magellan_herdmod", 20.0f);
        verify(herdEngDmg).modifyMult("magellan_herdmod", 1.5f);
        // Safe DEFAULT hullSize (deceleration not zeroed) and null hullSize guard
        herd.applyEffectsBeforeShipCreation(ShipAPI.HullSize.DEFAULT, herdStats, "magellan_herdmod_def");
        verify(herdDecel).modifyMult("magellan_herdmod_def", 1.0f);
        assertDoesNotThrow(() -> herd.applyEffectsBeforeShipCreation(null, herdStats, "magellan_herdmod_null"));

        // 4. magellan_ClassicDesignB
        magellan_ClassicDesignB classicB = new magellan_ClassicDesignB();
        MutableShipStatsAPI cbStats = mock(MutableShipStatsAPI.class);
        StatBonus cbBRange = mock(StatBonus.class);
        StatBonus cbERange = mock(StatBonus.class);
        StatBonus cbEng = mock(StatBonus.class);
        MutableStat cbMalf = mock(MutableStat.class);
        DynamicStatsAPI cbDyn = mock(DynamicStatsAPI.class);
        StatBonus cbRec = mock(StatBonus.class);
        when(cbStats.getBallisticWeaponRangeBonus()).thenReturn(cbBRange);
        when(cbStats.getEnergyWeaponRangeBonus()).thenReturn(cbERange);
        when(cbStats.getEngineHealthBonus()).thenReturn(cbEng);
        when(cbStats.getCriticalMalfunctionChance()).thenReturn(cbMalf);
        when(cbStats.getDynamic()).thenReturn(cbDyn);
        when(cbDyn.getMod("individual_ship_recovery_mod")).thenReturn(cbRec);
        classicB.applyEffectsBeforeShipCreation(ShipAPI.HullSize.CRUISER, cbStats, "magellan_classicdesign_b");
        verify(cbBRange).modifyPercent("magellan_classicdesign_b", 20.0f);
        verify(cbERange).modifyPercent("magellan_classicdesign_b", 20.0f);
        verify(cbEng).modifyPercent("magellan_classicdesign_b", 50.0f);
        verify(cbMalf).modifyMult(eq("magellan_classicdesign_b"), floatThat(v -> Math.abs(v - 0.75f) < 0.001f));
        verify(cbRec).modifyFlat("magellan_classicdesign_b", 1000.0f);

        // 5. magellan_Autodef
        magellan_Autodef autodef = new magellan_Autodef();
        MutableShipStatsAPI adStats = mock(MutableShipStatsAPI.class);
        StatBonus adWep = mock(StatBonus.class);
        StatBonus adEng = mock(StatBonus.class);
        MutableStat adZf = mock(MutableStat.class);
        MutableStat adZfMin = mock(MutableStat.class);
        StatBonus adFtrRng = mock(StatBonus.class);
        DynamicStatsAPI adDyn = mock(DynamicStatsAPI.class);
        MutableStat adDmodEff = mock(MutableStat.class);
        StatBonus adDmodProb = mock(StatBonus.class);
        MutableStat adMalf = mock(MutableStat.class);
        StatBonus adRec = mock(StatBonus.class);
        when(adStats.getWeaponHealthBonus()).thenReturn(adWep);
        when(adStats.getEngineHealthBonus()).thenReturn(adEng);
        when(adStats.getZeroFluxSpeedBoost()).thenReturn(adZf);
        when(adStats.getZeroFluxMinimumFluxLevel()).thenReturn(adZfMin);
        when(adStats.getFighterWingRange()).thenReturn(adFtrRng);
        when(adStats.getDynamic()).thenReturn(adDyn);
        when(adDyn.getStat("dmod_effect_mult")).thenReturn(adDmodEff);
        when(adDyn.getMod("dmod_acquire_prob_mod")).thenReturn(adDmodProb);
        when(adDyn.getMod("individual_ship_recovery_mod")).thenReturn(adRec);
        when(adStats.getCriticalMalfunctionChance()).thenReturn(adMalf);
        autodef.applyEffectsBeforeShipCreation(ShipAPI.HullSize.FRIGATE, adStats, "magellan_autodef");
        verify(adWep).modifyPercent("magellan_autodef", 50.0f);
        verify(adEng).modifyPercent("magellan_autodef", 50.0f);
        verify(adZf).modifyMult("magellan_autodef", 1.4f);
        verify(adZfMin).modifyFlat("magellan_autodef", 0.02f);
        verify(adFtrRng).modifyMult("magellan_autodef", 0.5f);
        verify(adDmodEff).modifyMult("magellan_autodef", 0.75f);
        verify(adDmodProb).modifyMult(eq("magellan_autodef"), floatThat(v -> Math.abs(v - 0.75f) < 0.001f));
        verify(adMalf).modifyMult(eq("magellan_autodef"), floatThat(v -> Math.abs(v - 0.75f) < 0.001f));
        verify(adRec).modifyFlat("magellan_autodef", 1000.0f);
        assertFalse(autodef.affectsOPCosts());
    }
}

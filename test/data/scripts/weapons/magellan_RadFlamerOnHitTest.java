package data.scripts.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_RadFlamerOnHitTest {
    @Test
    public void torchDealsFiftyUnmitigatedArmorDamage() {
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            SettingsAPI settings = mock(SettingsAPI.class);
            CombatEngineAPI engine = mock(CombatEngineAPI.class);
            global.when(Global::getSettings).thenReturn(settings);
            global.when(Global::getCombatEngine).thenReturn(engine);
            when(settings.getSprite("misc", "nebula_particles")).thenReturn(mock(SpriteAPI.class));
            DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
            when(projectile.getProjectileSpecId()).thenReturn("magellan_radflamer_shot");
            ShipAPI target = mock(ShipAPI.class);
            ArmorGridAPI grid = mock(ArmorGridAPI.class);
            MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
            MutableStat damageMult = mock(MutableStat.class);
            when(target.getArmorGrid()).thenReturn(grid);
            when(target.getMutableStats()).thenReturn(stats);
            when(stats.getArmorDamageTakenMult()).thenReturn(damageMult);
            when(damageMult.getModifiedValue()).thenReturn(1f);
            when(grid.getGrid()).thenReturn(new float[5][5]);
            when(grid.getCellAtLocation(any(Vector2f.class))).thenReturn(new int[]{2, 2});
            when(grid.getArmorValue(anyInt(), anyInt())).thenReturn(100f);
            when(grid.getMaxArmorInCell()).thenReturn(100f);
            CombatEntityAPI entity = mock(CombatEntityAPI.class);
            when(entity.getLocation()).thenReturn(new Vector2f());
            magellan_RadFlamerOnHit effect = new magellan_RadFlamerOnHit(projectile, target, new Vector2f());
            effect.init(entity);
            for (int i = 0; i < magellan_RadFlamerOnHit.NUM_TICKS; i++) effect.dealDamage();
            ArgumentCaptor<Float> remaining = ArgumentCaptor.forClass(Float.class);
            verify(grid, times(21 * magellan_RadFlamerOnHit.NUM_TICKS))
                    .setArmorValue(anyInt(), anyInt(), remaining.capture());
            double damage = remaining.getAllValues().stream().mapToDouble(value -> 100f - value).sum();
            assertEquals(50.0, damage, 0.01);
        }
    }

    @Test
    public void inactiveTargetReceivesNoFurtherDamage() {
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            CombatEngineAPI engine = mock(CombatEngineAPI.class);
            global.when(Global::getCombatEngine).thenReturn(engine);
            global.when(Global::getSoundPlayer).thenReturn(mock(SoundPlayerAPI.class));
            DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
            when(projectile.getProjectileSpecId()).thenReturn("magellan_radflamer_shot");
            ShipAPI target = mock(ShipAPI.class);
            when(target.getLocation()).thenReturn(new Vector2f());
            when(target.getVelocity()).thenReturn(new Vector2f());
            CombatEntityAPI entity = mock(CombatEntityAPI.class);
            when(entity.getLocation()).thenReturn(new Vector2f());
            magellan_RadFlamerOnHit effect = spy(new magellan_RadFlamerOnHit(projectile, target, new Vector2f()));
            effect.init(entity);
            effect.advance(1f);
            verify(effect, never()).dealDamage();
        }
    }
}

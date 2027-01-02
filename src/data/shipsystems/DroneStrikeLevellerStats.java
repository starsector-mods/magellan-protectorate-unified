package data.shipsystems;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.impl.combat.DroneStrikeStatsAIInfoProvider;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.FighterLaunchBayAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI.SystemState;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.Misc;

// below is mostly a copy of the vanilla DroneStrikeStats script

public class DroneStrikeLevellerStats extends BaseShipSystemScript implements DroneStrikeStatsAIInfoProvider {

	public static class DroneMissileScript extends BaseCombatLayeredRenderingPlugin {
		protected ShipAPI drone;
		protected MissileAPI missile;
		protected boolean done;

		public DroneMissileScript(ShipAPI drone, MissileAPI missile) {
			super();
			this.drone = drone;
			this.missile = missile;
			missile.setNoFlameoutOnFizzling(true);
		}

		@Override
		public void advance(float amount) {
			super.advance(amount);
			
			if (done) return;
			
			CombatEngineAPI engine = Global.getCombatEngine();
			if (engine == null || drone == null || missile == null) {
				done = true;
				return;
			}
			if (engine.isPaused()) return;
			
			missile.setEccmChanceOverride(1f);
			missile.setOwner(drone.getOriginalOwner());

			drone.getLocation().set(missile.getLocation());
			drone.getVelocity().set(missile.getVelocity());
			drone.setCollisionClass(CollisionClass.FIGHTER);
			drone.setFacing(missile.getFacing());
			if (drone.getEngineController() != null) {
				drone.getEngineController().fadeToOtherColor(this, new Color(0,0,0,0), new Color(0,0,0,0), 1f, 1f);
			}

			
			float dist = Misc.getDistance(missile.getLocation(), missile.getStart());
			float jitterFraction = missile.getMaxRange() > 0f ? dist / missile.getMaxRange() : 0f;
			if (missile.getMaxFlightTime() > 0f) {
				jitterFraction = Math.max(jitterFraction, missile.getFlightTime() / missile.getMaxFlightTime());
			}
			jitterFraction = Math.max(0f, Math.min(1f, jitterFraction));
			
			missile.setSpriteAlphaOverride(0f);
			float jitterMax = 1f + 10f * jitterFraction;
			drone.setJitter(this, new Color(255,100,50, (int)(25 + 50 * jitterFraction)), 1f, 10, 1f, jitterMax);
			
			
			
			boolean droneDestroyed = drone.isHulk() || drone.getHitpoints() <= 0;
			if (missile.isFizzling() || (missile.getHitpoints() <= 0 && !missile.didDamage()) || droneDestroyed) {
				drone.getVelocity().set(0, 0);
				missile.getVelocity().set(0, 0);
				
				if (!droneDestroyed) {
					Vector2f damageFrom = new Vector2f(drone.getLocation());
					damageFrom = Misc.getPointWithinRadius(damageFrom, 20);
					engine.applyDamage(drone, damageFrom, 1000000f, DamageType.ENERGY, 0, true, false, drone, false);
				}
				missile.interruptContrail();
				engine.removeEntity(drone);
				engine.removeEntity(missile);
				
				missile.explode();
				
				done = true;
				return;
			}
			if (missile.didDamage()) {
				drone.getVelocity().set(0, 0);
				missile.getVelocity().set(0, 0);
				
				Vector2f damageFrom = new Vector2f(drone.getLocation());
				damageFrom = Misc.getPointWithinRadius(damageFrom, 20);
				engine.applyDamage(drone, damageFrom, 1000000f, DamageType.ENERGY, 0, true, false, drone, false);
				missile.interruptContrail();
				engine.removeEntity(drone);
				engine.removeEntity(missile);
				done = true;
				return;
			}
			
		}

		@Override
		public boolean isExpired() {
			return done;
		}
		
		
	}
	
	
	
	private static final Color FLASH_COLOR = new Color(255, 100, 50, 255);
	private static final Vector2f ZERO = new Vector2f();
	private static final String WEAPON_DATA_KEY_PREFIX = "magellan_ds_lev_weapon_";
	private static final String MISSILE_SPEED_KEY_PREFIX = "magellan_ds_lev_speed_";
	private static final String FORCE_TARGET_KEY = "magellan_ds_lev_force_target";

	protected String getWeaponId() {
		return "magellan_swarmfighter_missile";
	}
	protected int getNumToFire() {
		return 1;
	}

	protected WeaponAPI getOrCreateWeapon(ShipAPI ship) {
		if (ship == null) return null;
		String weaponId = getWeaponId();
		String key = WEAPON_DATA_KEY_PREFIX + weaponId;
		if (ship.getCustomData() != null) {
			Object existing = ship.getCustomData().get(key);
			if (existing instanceof WeaponAPI) {
				return (WeaponAPI) existing;
			}
		}
		CombatEngineAPI engine = Global.getCombatEngine();
		if (engine == null) return null;
		WeaponAPI created = engine.createFakeWeapon(ship, weaponId);
		if (created != null) {
			if (ship.getCustomData() != null) {
				ship.getCustomData().put(key, created);
			}
			if (engine.getCustomData() != null && created.getProjectileSpeed() > 0f) {
				engine.getCustomData().put(MISSILE_SPEED_KEY_PREFIX + weaponId, created.getProjectileSpeed());
			}
		}
		return created;
	}
	
	public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
		if (stats == null) return;
		ShipAPI ship = (stats.getEntity() instanceof ShipAPI) ? (ShipAPI) stats.getEntity() : null;
		if (ship == null) return;
		
		String firedKey = "magellan_ds_lev_fired_" + id;
		boolean fired = ship.getCustomData() != null && Boolean.TRUE.equals(ship.getCustomData().get(firedKey));

		if (effectLevel > 0 && !fired) {
			getOrCreateWeapon(ship);
			List<ShipAPI> drones = getDrones(ship);
			if (!drones.isEmpty()) {
				for (ShipAPI drone : drones) {
					drone.setExplosionScale(0.67f);
					drone.setExplosionVelocityOverride(ZERO);
					drone.setExplosionFlashColorOverride(FLASH_COLOR);
				}
				ShipAPI target = findTarget(ship);
				convertDrones(ship, target, firedKey);
			}
		} else if (state == State.IDLE && fired) {
			ship.getCustomData().remove(firedKey);
		}
	}
	
	public void convertDrones(ShipAPI ship, final ShipAPI target) {
		convertDrones(ship, target, "magellan_ds_lev_fired_default");
	}

	private void convertDrones(ShipAPI ship, final ShipAPI target, String firedKey) {
		CombatEngineAPI engine = Global.getCombatEngine();
		if (engine == null || ship == null) return;
		WeaponAPI shipWeapon = getOrCreateWeapon(ship);
		if (ship.getCustomData() != null) {
			ship.getCustomData().put(firedKey, Boolean.TRUE);
		}
		setForceNextTarget(null);
		int num = 0;
		
		List<ShipAPI> drones = getDrones(ship);
		if (target != null) {
			Collections.sort(drones, new Comparator<ShipAPI>() {
				public int compare(ShipAPI o1, ShipAPI o2) {
					float d1 = Misc.getDistance(o1.getLocation(), target.getLocation());
					float d2 = Misc.getDistance(o2.getLocation(), target.getLocation());
					return (int)Math.signum(d1 - d2);
				}
			});
		} else {
			Collections.shuffle(drones);
		}
		
		for (ShipAPI drone : drones) {
			if (num < getNumToFire()) {
				Object spawned = engine.spawnProjectile(
						ship, shipWeapon, getWeaponId(), 
						new Vector2f(drone.getLocation()), drone.getFacing(), new Vector2f(drone.getVelocity()));
				if (!(spawned instanceof MissileAPI)) {
					num++;
					continue;
				}
				MissileAPI missile = (MissileAPI) spawned;
				if (target != null && missile.getAI() instanceof GuidedMissileAI) {
					GuidedMissileAI ai = (GuidedMissileAI) missile.getAI();
					ai.setTarget(target);
				}
				missile.setEmpResistance(10000);
				
				float base = missile.getMaxRange();
				float max = getMaxRange(ship);
				missile.setMaxRange(max);
				if (base > 0f) {
					missile.setMaxFlightTime(missile.getMaxFlightTime() * max / base);
				}
				
				if (drone.getWing() != null) {
					drone.getWing().removeMember(drone);
				}
				drone.setWing(null);
				drone.setExplosionFlashColorOverride(new Color(255, 100, 50, 255));
				engine.addLayeredRenderingPlugin(new DroneMissileScript(drone, missile));
				
				
				float thickness = 26f;
				float coreWidthMult = 0.67f;
				EmpArcEntityAPI arc = engine.spawnEmpArcVisual(ship.getLocation(), ship,
						missile.getLocation(), missile, thickness, new Color(255,100,100,255), Color.white);
				if (arc != null) {
					arc.setCoreWidthOverride(thickness * coreWidthMult);
					arc.setSingleFlickerMode();
				}
			} else {
				if (drone.getShipAI() != null) {
					drone.getShipAI().cancelCurrentManeuver();
				}
			}
			num++;
		}
	}
	
	
	public void unapply(MutableShipStatsAPI stats, String id) {
		// never called
	}
	
	protected ShipAPI findTarget(ShipAPI ship) {
		if (getDrones(ship).isEmpty()) {
			return null;
		}
		
		ShipAPI forcedTarget = getForceNextTarget();
		if (forcedTarget != null && forcedTarget.isAlive()) {
			return forcedTarget;
		}
		
		float range = getMaxRange(ship);
		CombatEngineAPI engine = Global.getCombatEngine();
		boolean player = engine != null && ship == engine.getPlayerShip();
		ShipAPI target = ship.getShipTarget();
		
		/*
		 * If not the player:
		 * The AI sets forceNextTarget, so if we're here, that target got destroyed in the last frame
		 * or it's using a different AI
		 * so, find *something* as a failsafe
		 */
		
		if (!player) {
			Object test = ship.getAIFlags() != null ? ship.getAIFlags().getCustom(AIFlags.MANEUVER_TARGET) : null;
			if (test instanceof ShipAPI) {
				target = (ShipAPI) test;
				float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
				float radSum = ship.getCollisionRadius() + target.getCollisionRadius();
				if (dist > range + radSum) target = null;
			}
			if (target == null && ship.getMouseTarget() != null) {
				target = Misc.findClosestShipEnemyOf(ship, ship.getMouseTarget(), HullSize.FRIGATE, range, true);
			}
			return target;
		}
		
		// Player ship
		
		// was set with R, so, respect that
		if (target != null) return target;
		
		// otherwise, find the nearest thing to the mouse cursor, regardless of if it's in range
		if (ship.getMouseTarget() != null) {
			target = Misc.findClosestShipEnemyOf(ship, ship.getMouseTarget(), HullSize.FIGHTER, Float.MAX_VALUE, true);
		}
		if (target != null && target.isFighter()) {
			ShipAPI nearbyShip = Misc.findClosestShipEnemyOf(ship, target.getLocation(), HullSize.FRIGATE, 100, false);
			if (nearbyShip != null) target = nearbyShip;
		}
		if (target == null) {
			target = Misc.findClosestShipEnemyOf(ship, ship.getLocation(), HullSize.FIGHTER, range, true);
		}
		
		return target;
	}

	
	public StatusData getStatusData(int index, State state, float effectLevel) {
		return null;
	}

	public List<ShipAPI> getDrones(ShipAPI ship) {
		List<ShipAPI> result = new ArrayList<ShipAPI>();
		if (ship == null || ship.getLaunchBaysCopy() == null) return result;
		for (FighterLaunchBayAPI bay : ship.getLaunchBaysCopy()) {
			if (bay == null || bay.getWing() == null || bay.getWing().getWingMembers() == null) continue;
			for (ShipAPI drone : bay.getWing().getWingMembers()) {
				result.add(drone);
			}
		}
		return result;
	}

	@Override
	public String getInfoText(ShipSystemAPI system, ShipAPI ship) {
		if (system == null || ship == null) return null;
		if (system.isOutOfAmmo()) return null;
		if (system.getState() != SystemState.IDLE) return null;
		
		if (getDrones(ship).isEmpty()) {
			return "NO DRONES";
		}
		
		float range = getMaxRange(ship);
		
		ShipAPI target = findTarget(ship);
		if (target == null) {
			if (ship.getMouseTarget() != null) {
				float dist = Misc.getDistance(ship.getLocation(), ship.getMouseTarget());
				float radSum = ship.getCollisionRadius();
				if (dist > range + radSum) {
					return "OUT OF RANGE";
				}
			}
			return "NO TARGET";
		}
		
		float dist = Misc.getDistance(ship.getLocation(), target.getLocation());
		float radSum = ship.getCollisionRadius() + target.getCollisionRadius();
		if (dist > range + radSum) {
			return "OUT OF RANGE";
		}
		
		return "READY";
	}

	
	@Override
	public boolean isUsable(ShipSystemAPI system, ShipAPI ship) {
		if (ship == null) return false;
		if (ship.getSystem() != null && ship.getSystem().getState() != SystemState.IDLE) {
			// preventing out-of-ammo click when launching last drone
			return true;
		}
		return !getDrones(ship).isEmpty();
	}
	
	public float getMaxRange(ShipAPI ship) {
		if (ship == null) return 1500f;
		WeaponAPI shipWeapon = getOrCreateWeapon(ship);
		float baseRange = shipWeapon != null ? shipWeapon.getRange() : 1500f;
		return ship.getMutableStats().getSystemRangeBonus().computeEffective(baseRange);
	}
	public boolean dronesUsefulAsPD() {
		return true;
	}
	public boolean droneStrikeUsefulVsFighters() {
		return false;
	}
	public int getMaxDrones() {	return 6;}
	public float getMissileSpeed() {
		CombatEngineAPI engine = Global.getCombatEngine();
		if (engine != null && engine.getCustomData() != null) {
			Object cached = engine.getCustomData().get(MISSILE_SPEED_KEY_PREFIX + getWeaponId());
			if (cached instanceof Float && ((Float) cached) > 0f) {
				return (Float) cached;
			}
		}
		return 500f;
	}
	public void setForceNextTarget(ShipAPI forceNextTarget) {
		CombatEngineAPI engine = Global.getCombatEngine();
		if (engine != null && engine.getCustomData() != null) {
			if (forceNextTarget == null) {
				engine.getCustomData().remove(FORCE_TARGET_KEY);
			} else {
				engine.getCustomData().put(FORCE_TARGET_KEY, forceNextTarget);
			}
		}
	}
	public ShipAPI getForceNextTarget() {
		CombatEngineAPI engine = Global.getCombatEngine();
		if (engine != null && engine.getCustomData() != null) {
			Object target = engine.getCustomData().get(FORCE_TARGET_KEY);
			if (target instanceof ShipAPI) {
				return (ShipAPI) target;
			}
		}
		return null;
	}
}









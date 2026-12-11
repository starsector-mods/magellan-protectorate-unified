package data.scripts.bounty;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Shared helpers for Magellan bar-event bounties:
 * randomized outer-system selection, safe outer-orbit placement outside star coronas,
 * player-involvement verification, and completion-flag checks.
 */
public final class magellan_BountyUtils {

    private static final float MIN_OUTER_ORBIT_RADIUS = 2500f;
    private static final float MAX_OUTER_ORBIT_RADIUS = 4500f;

    private magellan_BountyUtils() {}

    public static boolean isAnyMemoryFlagTrue(String... keys) {
        if (keys == null || Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return false;
        }
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        for (String key : keys) {
            if (key != null && mem.getBoolean(key)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPlayerResponsibleForDespawn(CampaignFleetAPI fleet, Object param, boolean playerEngaged) {
        if (param instanceof BattleAPI) {
            BattleAPI battle = (BattleAPI) param;
            return battle.isPlayerInvolved() && !battle.onPlayerSide(fleet);
        }
        return playerEngaged;
    }

    public static SectorEntityToken pickSafeHideout() {
        if (Global.getSector() == null || Global.getSector().getStarSystems() == null) {
            return null;
        }
        List<StarSystemAPI> systems = Global.getSector().getStarSystems();
        if (systems.isEmpty()) {
            return null;
        }

        List<StarSystemAPI> ruinsOuter = new ArrayList<>();
        List<StarSystemAPI> fringeOuter = new ArrayList<>();
        List<StarSystemAPI> safeAny = new ArrayList<>();
        List<StarSystemAPI> fallbackAny = new ArrayList<>();

        for (StarSystemAPI system : systems) {
            if (system == null) continue;
            fallbackAny.add(system);

            if (system.hasTag(Tags.SYSTEM_ABYSSAL) || system.hasPulsar()) continue;
            safeAny.add(system);

            boolean hasPlanets = system.getPlanets() != null && !system.getPlanets().isEmpty();
            boolean isCorePopulated = system.hasTag(Tags.THEME_CORE_POPULATED) || system.hasTag(Tags.THEME_CORE);
            boolean isHidden = system.hasTag(Tags.THEME_HIDDEN);
            if (!system.hasBlackHole() && !isCorePopulated && !isHidden) {
                if (system.hasTag(Tags.THEME_RUINS) && hasPlanets) {
                    ruinsOuter.add(system);
                } else if (hasPlanets) {
                    fringeOuter.add(system);
                }
            }
        }

        Random rand = new Random();
        List<StarSystemAPI> chosenPool = !ruinsOuter.isEmpty() ? ruinsOuter
                : (!fringeOuter.isEmpty() ? fringeOuter
                : (!safeAny.isEmpty() ? safeAny : fallbackAny));

        if (chosenPool.isEmpty()) {
            return null;
        }

        StarSystemAPI selected = chosenPool.get(rand.nextInt(chosenPool.size()));
        return pickSafeOrbitEntityInSystem(selected, rand);
    }

    public static SectorEntityToken pickSafeOrbitEntityInSystem(StarSystemAPI system, Random rand) {
        if (system == null) return null;
        if (rand == null) rand = new Random();

        SectorEntityToken star = system.getStar() != null ? system.getStar() : system.getCenter();
        Vector2f starLoc = star != null ? star.getLocation() : null;

        List<SectorEntityToken> outerUncolonizedPlanets = new ArrayList<>();
        List<SectorEntityToken> anyNonStarPlanets = new ArrayList<>();

        if (system.getPlanets() != null) {
            for (PlanetAPI planet : system.getPlanets()) {
                if (planet == null || planet.isStar()) continue;
                anyNonStarPlanets.add(planet);
                boolean uncolonized = planet.getMarket() == null || planet.getMarket().isPlanetConditionMarketOnly();
                boolean farFromStar = starLoc == null || planet.getLocation() == null
                        || Misc.getDistance(starLoc, planet.getLocation()) >= MIN_OUTER_ORBIT_RADIUS;
                if (uncolonized && farFromStar) {
                    outerUncolonizedPlanets.add(planet);
                }
            }
        }

        if (!outerUncolonizedPlanets.isEmpty()) {
            return outerUncolonizedPlanets.get(rand.nextInt(outerUncolonizedPlanets.size()));
        }

        List<SectorEntityToken> jumpPoints = system.getJumpPoints();
        if (jumpPoints != null && !jumpPoints.isEmpty()) {
            List<SectorEntityToken> outerJumpPoints = new ArrayList<>();
            for (SectorEntityToken jp : jumpPoints) {
                if (jp == null) continue;
                if (starLoc == null || jp.getLocation() == null
                        || Misc.getDistance(starLoc, jp.getLocation()) >= MIN_OUTER_ORBIT_RADIUS) {
                    outerJumpPoints.add(jp);
                }
            }
            if (!outerJumpPoints.isEmpty()) {
                return outerJumpPoints.get(rand.nextInt(outerJumpPoints.size()));
            }
        }

        if (!anyNonStarPlanets.isEmpty()) {
            return anyNonStarPlanets.get(rand.nextInt(anyNonStarPlanets.size()));
        }

        // Fall back to a safe outer orbit token (2500f-4500f from the star/center)
        Vector2f centerLoc = starLoc != null ? starLoc : new Vector2f(0f, 0f);
        float radius = MIN_OUTER_ORBIT_RADIUS + rand.nextFloat() * (MAX_OUTER_ORBIT_RADIUS - MIN_OUTER_ORBIT_RADIUS);
        Vector2f outerPos = Misc.getPointAtRadius(centerLoc, radius, rand);
        SectorEntityToken token = system.createToken(outerPos.x, outerPos.y);
        if (token != null) {
            return token;
        }
        return system.getCenter();
    }

    public static boolean isStarOrCenter(SectorEntityToken entity) {
        if (entity == null) return false;
        if (entity instanceof PlanetAPI && ((PlanetAPI) entity).isStar()) return true;
        StarSystemAPI sys = entity.getStarSystem();
        return sys != null && (entity == sys.getCenter() || entity == sys.getStar());
    }

    public static Vector2f computeSafeSpawnLocation(SectorEntityToken hideout) {
        if (hideout == null || hideout.getLocation() == null) {
            return null;
        }
        Random rand = new Random();
        if (isStarOrCenter(hideout)) {
            float radius = MIN_OUTER_ORBIT_RADIUS + rand.nextFloat() * (MAX_OUTER_ORBIT_RADIUS - MIN_OUTER_ORBIT_RADIUS);
            return Misc.getPointAtRadius(hideout.getLocation(), radius, rand);
        }
        float radius = Math.max(400f, hideout.getRadius() + 250f);
        return Misc.getPointAtRadius(hideout.getLocation(), radius, rand);
    }

    public static SectorEntityToken getSafeOrbitAnchor(SectorEntityToken hideout, Vector2f spawnPos) {
        if (hideout == null) return null;
        if (isStarOrCenter(hideout) && spawnPos != null && hideout.getContainingLocation() != null) {
            SectorEntityToken token = hideout.getContainingLocation().createToken(spawnPos.x, spawnPos.y);
            if (token != null) {
                return token;
            }
        }
        return hideout;
    }
}

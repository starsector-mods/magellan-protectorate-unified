package data.scripts.magellan.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;

public class MagellanReplinkerListener extends BaseCampaignEventListener {
	
	private static final String MP_FAC_ID = "magellan_protectorate";
	private static final String BC_FAC_ID = "magellan_blackcollar";
	private static final String ST_FAC_ID = "magellan_startigers";
	private static final String YT_FAC_ID = "magellan_yellowtail";
	private static final String[] SUB_FACTION_IDS = new String[]{BC_FAC_ID, ST_FAC_ID, YT_FAC_ID};
	public static final String LAST_SYNCED_MP_REP_KEY = "$magellan_lastSyncedProtectorateRep";
	private static final float BLACKCOLLAR_STORY_REP_BONUS = 0.10f;

	public MagellanReplinkerListener() {
		super(true);
	}

	private static boolean isBlackcollarBaseStoryDone(SectorAPI sector) {
		if (sector == null) return false;
		MemoryAPI playerMem = sector.getPlayerMemoryWithoutUpdate();
		if (playerMem != null && (playerMem.getBoolean("$magellan_blackcollarBaseStoryDone")
				|| playerMem.getBoolean("magellan_blackcollarBaseStoryDone"))) {
			return true;
		}
		MemoryAPI globalMem = sector.getMemoryWithoutUpdate();
		if (globalMem != null && (globalMem.getBoolean("$magellan_blackcollarBaseStoryDone")
				|| globalMem.getBoolean("magellan_blackcollarBaseStoryDone"))) {
			return true;
		}
		return false;
	}

	/**
	 * Initializes minor Magellan sub-faction reputations to match the Protectorate on a new game,
	 * recording the baseline Protectorate reputation so subsequent syncs propagate only deltas.
	 */
	public static void initRepToMagellan() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		FactionAPI protectorate = sector.getFaction(MP_FAC_ID);
		if (protectorate == null) return;

		float mpRep = protectorate.getRelToPlayer().getRel();
		if (sector.getMemoryWithoutUpdate() != null) {
			sector.getMemoryWithoutUpdate().set(LAST_SYNCED_MP_REP_KEY, mpRep);
		}
		for (String subId : SUB_FACTION_IDS) {
			FactionAPI sub = sector.getFaction(subId);
			if (sub != null) {
				float target = mpRep;
				if (BC_FAC_ID.equals(subId) && isBlackcollarBaseStoryDone(sector)) {
					target += BLACKCOLLAR_STORY_REP_BONUS;
				}
				sub.getRelToPlayer().setRel(Math.max(-1f, Math.min(1f, target)));
			}
		}
	}

	/**
	 * Propagates Protectorate player-reputation deltas to minor Magellan sub-factions without
	 * clobbering direct reputation gains or losses earned with those sub-factions.
	 */
	public static void syncRepToMagellan() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		FactionAPI protectorate = sector.getFaction(MP_FAC_ID);
		if (protectorate == null) return;

		float mpRep = protectorate.getRelToPlayer().getRel();
		MemoryAPI mem = sector.getMemoryWithoutUpdate();
		if (mem == null) return;

		if (!mem.contains(LAST_SYNCED_MP_REP_KEY)) {
			// Record current Protectorate reputation as baseline without wiping existing sub-faction rep
			mem.set(LAST_SYNCED_MP_REP_KEY, mpRep);
			return;
		}

		float lastMpRep = mem.getFloat(LAST_SYNCED_MP_REP_KEY);
		float delta = mpRep - lastMpRep;
		if (Math.abs(delta) <= 1e-5f) {
			return;
		}

		mem.set(LAST_SYNCED_MP_REP_KEY, mpRep);
		for (String subId : SUB_FACTION_IDS) {
			FactionAPI sub = sector.getFaction(subId);
			if (sub != null) {
				float newRep = Math.max(-1f, Math.min(1f, sub.getRelToPlayer().getRel() + delta));
				sub.getRelToPlayer().setRel(newRep);
			}
		}
	}
	
	//Make scientist at Pariya an agent of Tichel
	@Override
	public void reportPlayerOpenedMarket(MarketAPI market) {
		if (market == null) return;
		if (!"magellan_planet_pariya".equals(market.getId()) && !"Pariya".equals(market.getName())) return;
		for (int i = 0; i < market.getPeopleCopy().size(); i++) {
			PersonAPI p = (PersonAPI) market.getPeopleCopy().get(i);
			if (p != null && "scientist".equals(p.getPostId())) {
				p.setFaction(YT_FAC_ID);
				p.setPostId("seniorExecutive");
				p.setRankId("agent");
			}
		}
	}
	@Override
	public void reportPlayerReputationChange(String faction, float delta) {
		if (MP_FAC_ID.equals(faction)) syncRepToMagellan();
	}
}
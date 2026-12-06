package data.scripts.magellan.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;

public class MagellanReplinkerListener extends BaseCampaignEventListener {
	
	private static String MP_FAC_ID = "magellan_protectorate";
	private static String BC_FAC_ID = "magellan_blackcollar";
	private static String ST_FAC_ID = "magellan_startigers";
	private static String YT_FAC_ID = "magellan_yellowtail";

	public MagellanReplinkerListener() {
		super(true);
	}
	
	/**
	 * sync player reputations of various minor Magellan factions with the Protectorate, also called on startup/game load
	 */
	public static void syncRepToMagellan() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		if (sector.getFaction(MP_FAC_ID) != null) {
			float mpRep = sector.getFaction(MP_FAC_ID).getRelToPlayer().getRel();
			if (sector.getFaction(BC_FAC_ID) != null) {
				sector.getFaction(BC_FAC_ID).getRelToPlayer().setRel(mpRep);
			}
			if (sector.getFaction(ST_FAC_ID) != null) {
				sector.getFaction(ST_FAC_ID).getRelToPlayer().setRel(mpRep);
			}
			if (sector.getFaction(YT_FAC_ID) != null) {
				sector.getFaction(YT_FAC_ID).getRelToPlayer().setRel(mpRep);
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
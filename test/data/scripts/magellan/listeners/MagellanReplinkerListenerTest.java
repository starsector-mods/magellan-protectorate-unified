package data.scripts.magellan.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.RelationshipAPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class MagellanReplinkerListenerTest {

    private SectorAPI sectorMock;
    private MemoryAPI memoryMock;
    private Map<String, Object> memStore;
    private Map<String, Float> repValues;

    private FactionAPI mockFaction(String id, float initialRep) {
        FactionAPI f = mock(FactionAPI.class);
        RelationshipAPI rel = mock(RelationshipAPI.class);
        repValues.put(id, initialRep);
        when(f.getRelToPlayer()).thenReturn(rel);
        when(rel.getRel()).thenAnswer(inv -> repValues.get(id));
        doAnswer(inv -> {
            repValues.put(id, (Float) inv.getArgument(0));
            return null;
        }).when(rel).setRel(anyFloat());
        when(sectorMock.getFaction(id)).thenReturn(f);
        return f;
    }

    @BeforeEach
    public void setUp() {
        sectorMock = mock(SectorAPI.class);
        memoryMock = mock(MemoryAPI.class);
        memStore = new HashMap<>();
        repValues = new HashMap<>();

        when(sectorMock.getMemoryWithoutUpdate()).thenReturn(memoryMock);
        doAnswer(inv -> {
            memStore.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(memoryMock).set(anyString(), any());
        when(memoryMock.contains(anyString())).thenAnswer(inv -> memStore.containsKey(inv.getArgument(0)));
        when(memoryMock.getFloat(anyString())).thenAnswer(inv -> {
            Object v = memStore.get(inv.getArgument(0));
            return v instanceof Number ? ((Number) v).floatValue() : 0f;
        });

        mockFaction("magellan_protectorate", 0.0f);
        mockFaction("magellan_blackcollar", 0.0f);
        mockFaction("magellan_startigers", 0.0f);
        mockFaction("magellan_yellowtail", 0.0f);
    }

    @Test
    public void testSyncPreservesDirectSubfactionRepAndPropagatesDeltas() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);

            // New game init
            MagellanReplinkerListener.initRepToMagellan();
            assertEquals(0.0f, repValues.get("magellan_yellowtail"), 0.001f);

            // Player directly gains +0.20 with Yellowtail and +0.10 with Blackcollar
            repValues.put("magellan_yellowtail", 0.20f);
            repValues.put("magellan_blackcollar", 0.10f);

            // Reload save (Protectorate rep unchanged) -> direct rep MUST NOT be wiped
            MagellanReplinkerListener.syncRepToMagellan();
            assertEquals(0.20f, repValues.get("magellan_yellowtail"), 0.001f);
            assertEquals(0.10f, repValues.get("magellan_blackcollar"), 0.001f);
            assertEquals(0.00f, repValues.get("magellan_startigers"), 0.001f);

            // Protectorate rep increases by +0.15 -> delta propagates to all subfactions without clobbering offsets
            repValues.put("magellan_protectorate", 0.15f);
            MagellanReplinkerListener.syncRepToMagellan();
            assertEquals(0.35f, repValues.get("magellan_yellowtail"), 0.001f);
            assertEquals(0.25f, repValues.get("magellan_blackcollar"), 0.001f);
            assertEquals(0.15f, repValues.get("magellan_startigers"), 0.001f);
        }
    }

    @Test
    public void testLegacySaveWithoutBaselineKeyDoesNotWipeDirectRep() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);

            repValues.put("magellan_protectorate", 0.10f);
            repValues.put("magellan_yellowtail", 0.55f);

            // First sync on legacy save records baseline without wiping Yellowtail rep
            MagellanReplinkerListener.syncRepToMagellan();
            assertEquals(0.55f, repValues.get("magellan_yellowtail"), 0.001f);
            assertEquals(0.10f, memoryMock.getFloat(MagellanReplinkerListener.LAST_SYNCED_MP_REP_KEY), 0.001f);
        }
    }
}

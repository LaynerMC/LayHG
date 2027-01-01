package net.laynermc.layhg.integrations;

import net.laynermc.layhg.party.Party;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PartyTest {
    @Test
    void keepsLeaderFirstAndTracksMembership() {
        UUID leader=UUID.randomUUID(), member=UUID.randomUUID();
        Party party=new Party(leader);
        assertTrue(party.addMember(member));
        assertEquals(leader,party.getLeader());
        assertTrue(party.isMember(member));
        assertEquals(2,party.size());
    }

    @Test
    void promotesMemberAndRemovesMembers() {
        UUID leader=UUID.randomUUID(), member=UUID.randomUUID();
        Party party=new Party(leader);
        party.addMember(member);
        assertTrue(party.promote(member));
        assertEquals(member,party.getLeader());
        assertTrue(party.removeMember(leader));
        assertFalse(party.isMember(leader));
        assertEquals(1,party.size());
    }

    @Test
    void rejectsDuplicateMembersAndInvalidPromotion() {
        UUID leader=UUID.randomUUID(), member=UUID.randomUUID();
        Party party=new Party(leader);
        assertFalse(party.addMember(leader));
        assertFalse(party.promote(member));
        assertFalse(party.removeMember(member));
    }
}

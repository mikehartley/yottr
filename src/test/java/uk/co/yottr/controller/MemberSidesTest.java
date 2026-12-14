package uk.co.yottr.controller;

import org.junit.jupiter.api.Test;
import uk.co.yottr.model.Sides;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The pages and actions only for crew or only for owners, asked for by members on the other side. The controllers'
 * own tests cover them for members who are on that side.
 */
public class MemberSidesTest extends AbstractControllerTest {

    @Test
    public void crewAreSentToMyDetailsFromOwnersPages() throws Exception {
        when(mockUserRepository.findSides("crew")).thenReturn(new Sides(true, false));

        for (String page : new String[] { "/s/listings/new", "/s/listings/mine", "/s/crew/find" }) {
            mockMvc.perform(get(page).principal(() -> "crew"))
                    .andExpect(redirectedUrl("/s/myDetails?forOwners#sides"));
        }
    }

    @Test
    public void ownersAreSentToMyDetailsFromCrewPages() throws Exception {
        when(mockUserRepository.findSides("owner")).thenReturn(new Sides(false, true));

        for (String page : new String[] { "/s/listings/saved", "/s/crew" }) {
            mockMvc.perform(get(page).principal(() -> "owner"))
                    .andExpect(redirectedUrl("/s/myDetails?forCrew#sides"));
        }
    }

    @Test
    public void crewCantPostAListing() throws Exception {
        when(mockUserRepository.findSides("crew")).thenReturn(new Sides(true, false));

        mockMvc.perform(post("/s/listings/new").principal(() -> "crew"))
                .andExpect(status().isForbidden());
    }

    @Test
    public void ownersCantSaveAListingAskToCrewOrMakeACrewProfile() throws Exception {
        when(mockUserRepository.findSides("owner")).thenReturn(new Sides(false, true));

        for (String action : new String[] { "/s/listings/abc/save", "/s/listings/abc/crew", "/s/crewProfile" }) {
            mockMvc.perform(post(action).principal(() -> "owner"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    public void unsavingOrRemovingTheirCrewProfileStillWorksForAnOwner() throws Exception {
        when(mockUserRepository.findSides("owner")).thenReturn(new Sides(false, true));

        mockMvc.perform(post("/s/listings/abc/unsave").principal(() -> "owner"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/s/crewProfile/delete").principal(() -> "owner"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    public void aMemberOnBothSidesGetsThePage() throws Exception {
        mockMvc.perform(get("/s/listings/saved").principal(() -> "both"))
                .andExpect(status().isOk());
    }
}

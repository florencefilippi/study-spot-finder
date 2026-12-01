package com.studyspotfinder.studyspot.stories;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.studyspotfinder.studyspot.model.Spot;
import com.studyspotfinder.studyspot.repository.SpotRepository;
import com.studyspotfinder.studyspot.service.GeocodingService;

// Shared setup for the story tests.
@SpringBootTest
@Transactional
abstract class StoryTestBase {

    // coordinates the fake geocoder returns for any address (SFU Burnaby)
    protected static final double LAT = 49.2781;
    protected static final double LON = -122.9199;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    protected SpotRepository spots;

    @MockitoBean
    protected GeocodingService geocodingService;

    protected MockMvc mvc;

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(geocodingService.geocode(anyString()))
                .thenReturn(Optional.of(new GeocodingService.Coordinates(LAT, LON)));
    }

   
    protected RequestPostProcessor asUser() {
        return SecurityMockMvcRequestPostProcessors.user("testuser").roles("USER");
    }

    protected RequestPostProcessor asContributor() {
        return SecurityMockMvcRequestPostProcessors.user("testcontributor").roles("CONTRIBUTOR");
    }

    protected RequestPostProcessor asOtherContributor() {
        return SecurityMockMvcRequestPostProcessors.user("othercontributor").roles("CONTRIBUTOR");
    }

    protected RequestPostProcessor asAdmin() {
        return SecurityMockMvcRequestPostProcessors.user("testadmin").roles("ADMIN");
    }

   
    protected Spot saveSpot(String owner, String name) {
        Spot spot = new Spot(owner);
        spot.setName(name);
        spot.setType("Cafe");
        spot.setAddress("8888 University Dr, Burnaby, BC");
        spot.setLatitude(LAT);
        spot.setLongitude(LON);
        spot.setOpeningHours("8am-10pm");
        spot.setDescription("Quiet room with outlets");
        spot.setTags("quiet,outlets");
        return spots.save(spot);
    }
}

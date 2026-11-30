package com.campus.energy.service;

import com.campus.energy.dto.request.LoadConsumerDto;
import com.campus.energy.entity.LoadCategory;
import com.campus.energy.entity.LoadConsumer;
import com.campus.energy.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class LoadConsumerServiceTest {

    @Autowired
    private LoadConsumerService loadService;

    @Test
    @DisplayName("Get all loads sorted by priority")
    void testGetAllLoads() {
        List<LoadConsumer> loads = loadService.getAllLoads();
        assertFalse(loads.isEmpty(), "Should contain seeded load consumers");

        for (int i = 0; i < loads.size() - 1; i++) {
            assertTrue(loads.get(i).getPriority() <= loads.get(i + 1).getPriority(),
                    "Loads must be ordered by priority ascending");
        }
    }

    @Test
    @DisplayName("Get load by non-existent ID throws ResourceNotFoundException")
    void testGetLoadByIdNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> loadService.getLoadById(888888L));
    }

    @Test
    @DisplayName("Create valid load consumer and verify defaults")
    void testCreateLoad() {
        LoadConsumerDto dto = new LoadConsumerDto();
        dto.setName("New Student Hostel Block D");
        dto.setCategory(LoadCategory.HOSTEL);
        dto.setNominalPowerKw(55.0);
        dto.setPriority(2);
        dto.setCurtailable(false);
        dto.setEnabled(true);

        LoadConsumer created = loadService.createLoad(dto);
        assertNotNull(created.getId());
        assertEquals("New Student Hostel Block D", created.getName());
        assertEquals(LoadCategory.HOSTEL, created.getCategory());
        assertEquals("HOSTEL", created.getProfileReference());
    }

    @Test
    @DisplayName("Toggle enabled status of load consumer")
    void testToggleLoad() {
        List<LoadConsumer> loads = loadService.getAllLoads();
        LoadConsumer first = loads.get(0);
        boolean originalState = first.isEnabled();

        LoadConsumer toggled = loadService.toggleLoad(first.getId());
        assertEquals(!originalState, toggled.isEnabled());
    }
}

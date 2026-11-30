package com.campus.energy.service;

import com.campus.energy.dto.request.EnergySourceDto;
import com.campus.energy.entity.EnergySource;
import com.campus.energy.entity.SourceType;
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
class EnergySourceServiceTest {

    @Autowired
    private EnergySourceService sourceService;

    @Test
    @DisplayName("Get all sources sorted by priority")
    void testGetAllSources() {
        List<EnergySource> sources = sourceService.getAllSources();
        assertFalse(sources.isEmpty(), "Should contain seeded sources");

        for (int i = 0; i < sources.size() - 1; i++) {
            assertTrue(sources.get(i).getPriority() <= sources.get(i + 1).getPriority(),
                    "Sources should be sorted by priority ascending");
        }
    }

    @Test
    @DisplayName("Get source by non-existent ID throws ResourceNotFoundException")
    void testGetSourceByIdNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> sourceService.getSourceById(999999L));
    }

    @Test
    @DisplayName("Create valid solar source and retrieve it")
    void testCreateSolarSource() {
        EnergySourceDto dto = new EnergySourceDto();
        dto.setName("New Solar Array Phase III");
        dto.setType(SourceType.SOLAR);
        dto.setCapacityKw(120.0);
        dto.setCostPerKwh(0.025);
        dto.setPriority(2);
        dto.setEnabled(true);

        EnergySource created = sourceService.createSource(dto);
        assertNotNull(created.getId());
        assertEquals("New Solar Array Phase III", created.getName());
        assertEquals(SourceType.SOLAR, created.getType());
        assertNull(created.getBatteryCapacityKwh());
    }

    @Test
    @DisplayName("Create battery source without capacity throws IllegalArgumentException")
    void testCreateBatteryWithoutCapacityFails() {
        EnergySourceDto dto = new EnergySourceDto();
        dto.setName("Faulty Battery");
        dto.setType(SourceType.BATTERY);
        dto.setCapacityKw(50.0);
        dto.setCostPerKwh(0.01);
        dto.setPriority(3);
        dto.setBatteryCapacityKwh(null); // Missing required capacity for battery

        assertThrows(IllegalArgumentException.class, () -> sourceService.createSource(dto));
    }

    @Test
    @DisplayName("Toggle enabled status of energy source")
    void testToggleSource() {
        List<EnergySource> sources = sourceService.getAllSources();
        EnergySource first = sources.get(0);
        boolean originalState = first.isEnabled();

        EnergySource toggled = sourceService.toggleSource(first.getId());
        assertEquals(!originalState, toggled.isEnabled());
    }
}

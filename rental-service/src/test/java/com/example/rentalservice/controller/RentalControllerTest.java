package com.example.rentalservice.controller;

import com.example.rentalservice.dto.PagedResponse;
import com.example.rentalservice.dto.RentalDto;
import com.example.rentalservice.dto.RentalRequestDto;
import com.example.rentalservice.event.RentalReturnEventDto;
import com.example.rentalservice.exception.InventoryNotAvailableException;
import com.example.rentalservice.exception.RentalNotFoundException;
import com.example.rentalservice.service.RentalService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RentalController.class)
class RentalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RentalService rentalService;

    // ==========================================
    // POST /api/rentals Tests
    // ==========================================

    @Test
    void createRental_WithValidRequest_ReturnsCreated() throws Exception {
        // Arrange
        RentalRequestDto requestDto = new RentalRequestDto(1L, 1L, 1L);
        RentalDto responseDto = new RentalDto(
                100L,
                LocalDateTime.of(2026, 1, 15, 10, 0),
                1L,
                10L,
                "ACADEMY DINOSAUR",
                1L,
                null,
                1L
        );

        when(rentalService.createRental(any(RentalRequestDto.class))).thenReturn(responseDto);

        // Act & Assert
        mockMvc.perform(post("/api/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.rentalId").value(100))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.inventoryId").value(1))
                .andExpect(jsonPath("$.filmId").value(10))
                .andExpect(jsonPath("$.filmTitle").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.staffId").value(1))
                .andExpect(jsonPath("$.returnDate").doesNotExist());

        verify(rentalService).createRental(any(RentalRequestDto.class));
    }

    @Test
    void createRental_WhenInventoryNotAvailable_ReturnsConflictOrBadRequest() throws Exception {
        // Arrange
        RentalRequestDto requestDto = new RentalRequestDto(1L, 1L, 1L);
        when(rentalService.createRental(any(RentalRequestDto.class)))
                .thenThrow(new InventoryNotAvailableException("Inventory item with ID 1 is currently rented out."));

        // Act & Assert
        mockMvc.perform(post("/api/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Inventory item with ID 1 is currently rented out."));

        verify(rentalService).createRental(any(RentalRequestDto.class));
    }

    @Test
    void createRental_WithEmptyBody_ReturnsBadRequest() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation Failed"))
                .andExpect(jsonPath("$.details.inventoryId").exists())
                .andExpect(jsonPath("$.details.customerId").exists())
                .andExpect(jsonPath("$.details.staffId").exists());

        verifyNoInteractions(rentalService);
    }

    // ==========================================
    // PUT /api/rentals/{id}/return Tests
    // ==========================================

    @Test
    void processReturn_WithValidId_ReturnsOk() throws Exception {
        // Arrange
        Long rentalId = 100L;
        LocalDateTime returnDate = LocalDateTime.of(2026, 1, 20, 15, 30);
        RentalReturnEventDto returnEvent = RentalReturnEventDto.builder()
                .rentalId(rentalId)
                .customerId(1L)
                .customerEmail("MARY.SMITH@sakilacustomer.org")
                .inventoryId(1L)
                .filmId(10L)
                .filmTitle("ACADEMY DINOSAUR")
                .returnDate(returnDate)
                .build();

        when(rentalService.processReturn(rentalId)).thenReturn(returnEvent);

        // Act & Assert
        mockMvc.perform(put("/api/rentals/{id}/return", rentalId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.rentalId").value(100))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.inventoryId").value(1))
                .andExpect(jsonPath("$.filmId").value(10))
                .andExpect(jsonPath("$.filmTitle").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.customerEmail").value("MARY.SMITH@sakilacustomer.org"));

        verify(rentalService).processReturn(rentalId);
    }

    @Test
    void processReturn_WithNonExistentId_ReturnsNotFound() throws Exception {
        // Arrange
        Long rentalId = 999L;
        when(rentalService.processReturn(rentalId))
                .thenThrow(new RentalNotFoundException("Rental not found with ID: " + rentalId));

        // Act & Assert
        mockMvc.perform(put("/api/rentals/{id}/return", rentalId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Rental not found with ID: 999"));

        verify(rentalService).processReturn(rentalId);
    }

    @Test
    void processReturn_WithInvalidIdType_ReturnsBadRequest() throws Exception {
        // Act & Assert
        mockMvc.perform(put("/api/rentals/{id}/return", "invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Failed to convert parameter 'id' with value 'invalid-id'"));

        verifyNoInteractions(rentalService);
    }

    // ==========================================
    // GET /api/rentals/customer/{customerId} Tests
    // ==========================================

    @Test
    void getCustomerRentalHistory_WithValidCustomerId_ReturnsPagedResponse() throws Exception {
        // Arrange
        Long customerId = 1L;
        List<RentalDto> rentals = List.of(
                new RentalDto(101L, LocalDateTime.now(), 1L, 10L, "ACADEMY DINOSAUR", customerId, null, 1L),
                new RentalDto(102L, LocalDateTime.now(), 2L, 20L, "ACE GOLDFINGER", customerId, null, 1L)
        );
        PagedResponse<RentalDto> pagedResponse = new PagedResponse<>(
                rentals,
                new PagedResponse.PaginationMetadata(1, 20, 2L, 1)
        );

        when(rentalService.getCustomerRentalHistory(eq(customerId), any(Pageable.class)))
                .thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/rentals/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].rentalId").value(101))
                .andExpect(jsonPath("$.data[0].filmId").value(10))
                .andExpect(jsonPath("$.data[0].filmTitle").value("ACADEMY DINOSAUR"))
                .andExpect(jsonPath("$.data[1].rentalId").value(102))
                .andExpect(jsonPath("$.data[1].filmId").value(20))
                .andExpect(jsonPath("$.data[1].filmTitle").value("ACE GOLDFINGER"))
                .andExpect(jsonPath("$.pagination.page").value(1))
                .andExpect(jsonPath("$.pagination.size").value(20))
                .andExpect(jsonPath("$.pagination.total").value(2))
                .andExpect(jsonPath("$.pagination.totalPages").value(1));

        verify(rentalService).getCustomerRentalHistory(eq(customerId), any(Pageable.class));
    }

    @Test
    void getCustomerRentalHistory_WithEmptyHistory_ReturnsEmptyPagedResponse() throws Exception {
        // Arrange
        Long customerId = 2L;
        PagedResponse<RentalDto> pagedResponse = new PagedResponse<>(
                List.of(),
                new PagedResponse.PaginationMetadata(1, 20, 0L, 0)
        );

        when(rentalService.getCustomerRentalHistory(eq(customerId), any(Pageable.class)))
                .thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/rentals/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)))
                .andExpect(jsonPath("$.pagination.total").value(0));

        verify(rentalService).getCustomerRentalHistory(eq(customerId), any(Pageable.class));
    }

    @Test
    void getCustomerRentalHistory_WithInvalidCustomerId_ReturnsBadRequest() throws Exception {
        // Arrange
        Long customerId = -1L;
        when(rentalService.getCustomerRentalHistory(eq(customerId), any(Pageable.class)))
                .thenThrow(new IllegalArgumentException("Customer ID must not be null and must be a positive number"));

        // Act & Assert
        mockMvc.perform(get("/api/rentals/customer/{customerId}", customerId))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Customer ID must not be null and must be a positive number"));

        verify(rentalService).getCustomerRentalHistory(eq(customerId), any(Pageable.class));
    }
}
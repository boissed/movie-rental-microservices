package com.example.customerservice.controller;

import com.example.customerservice.dto.ActiveRentalDto;
import com.example.customerservice.dto.AddressDto;
import com.example.customerservice.dto.CreateAddressRequestDto;
import com.example.customerservice.dto.CreateCustomerRequestDto;
import com.example.customerservice.dto.CustomerDto;
import com.example.customerservice.dto.CustomerResponseDto;
import com.example.customerservice.dto.PagedResponse;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.service.CustomerService;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CustomerService customerService;

    // ==========================================
    // GET /api/customers Tests
    // ==========================================

    @Test
    void getAllCustomers_ReturnsPagedResponse() throws Exception {
        // Arrange
        List<CustomerDto> customers = List.of(
                CustomerDto.builder()
                        .customerId(1)
                        .storeId(1)
                        .firstName("John")
                        .lastName("Doe")
                        .email("john.doe@example.com")
                        .active(true)
                        .createDate(LocalDateTime.now())
                        .build(),
                CustomerDto.builder()
                        .customerId(2)
                        .storeId(1)
                        .firstName("Jane")
                        .lastName("Smith")
                        .email("jane.smith@example.com")
                        .active(true)
                        .createDate(LocalDateTime.now())
                        .build()
        );
        PagedResponse<CustomerDto> pagedResponse = new PagedResponse<>(
                customers,
                new PagedResponse.PaginationMetadata(1, 20, 2L, 1)
        );

        when(customerService.getAllCustomers(any(Pageable.class))).thenReturn(pagedResponse);

        // Act & Assert
        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].customerId").value(1))
                .andExpect(jsonPath("$.data[1].customerId").value(2))
                .andExpect(jsonPath("$.pagination.page").value(1))
                .andExpect(jsonPath("$.pagination.size").value(20))
                .andExpect(jsonPath("$.pagination.total").value(2))
                .andExpect(jsonPath("$.pagination.totalPages").value(1));

        verify(customerService).getAllCustomers(any(Pageable.class));
    }

    // ==========================================
    // GET /api/customers/{id} Tests
    // ==========================================

    @Test
    void getCustomerById_WithExistingId_ReturnsCustomer() throws Exception {
        // Arrange
        Integer customerId = 1;
        AddressDto addressDto = AddressDto.builder()
                .addressId(10)
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .city("Springfield")
                .country("United States")
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CustomerResponseDto responseDto = CustomerResponseDto.builder()
                .customerId(customerId)
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .active(true)
                .createDate(LocalDateTime.of(2026, 1, 15, 10, 0))
                .address(addressDto)
                .build();

        when(customerService.getCustomerById(customerId)).thenReturn(responseDto);

        // Act & Assert
        mockMvc.perform(get("/api/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.email").value("john.doe@example.com"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.address.address").value("123 Main St"))
                .andExpect(jsonPath("$.address.address2").value("Apt 4B"))
                .andExpect(jsonPath("$.address.district").value("Downtown"))
                .andExpect(jsonPath("$.address.city").value("Springfield"))
                .andExpect(jsonPath("$.address.country").value("United States"));

        verify(customerService).getCustomerById(customerId);
    }

    @Test
    void getCustomerById_WithNonExistentId_ReturnsNotFound() throws Exception {
        // Arrange
        Integer customerId = 999;
        when(customerService.getCustomerById(customerId))
                .thenThrow(new ResourceNotFoundException("Customer with ID " + customerId + " was not found"));

        // Act & Assert
        mockMvc.perform(get("/api/customers/{id}", customerId))
                .andExpect(status().isNotFound());

        verify(customerService).getCustomerById(customerId);
    }

    @Test
    void getCustomerById_WithInvalidIdType_ReturnsBadRequest() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/customers/{id}", "invalid-id"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerService);
    }

    // ==========================================
    // POST /api/customers Tests
    // ==========================================

    @Test
    void createCustomer_WithValidRequest_ReturnsCreated() throws Exception {
        // Arrange
        CreateAddressRequestDto addressRequest = CreateAddressRequestDto.builder()
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .cityId(1)
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CreateCustomerRequestDto requestDto = CreateCustomerRequestDto.builder()
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .address(addressRequest)
                .build();

        AddressDto addressDto = AddressDto.builder()
                .addressId(10)
                .address("123 Main St")
                .address2("Apt 4B")
                .district("Downtown")
                .city("Springfield")
                .country("United States")
                .postalCode("12345")
                .phone("555-1234")
                .build();

        CustomerResponseDto responseDto = CustomerResponseDto.builder()
                .customerId(1)
                .storeId(1)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .active(true)
                .createDate(LocalDateTime.of(2026, 1, 15, 10, 0))
                .address(addressDto)
                .build();

        when(customerService.createCustomer(any(CreateCustomerRequestDto.class))).thenReturn(responseDto);

        // Act & Assert
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.email").value("john.doe@example.com"))
                .andExpect(jsonPath("$.address.address").value("123 Main St"))
                .andExpect(jsonPath("$.address.city").value("Springfield"));

        verify(customerService).createCustomer(any(CreateCustomerRequestDto.class));
    }

    @Test
    void createCustomer_WithEmptyBody_ReturnsBadRequest() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerService);
    }

    // ==========================================
    // GET /api/customers/{id}/active-rentals Tests
    // ==========================================

    @Test
    void getActiveRentals_WithValidCustomerId_ReturnsRentalsList() throws Exception {
        // Arrange
        Integer customerId = 1;
        List<ActiveRentalDto> rentals = List.of(
                ActiveRentalDto.builder()
                        .rentalId(101L)
                        .rentalDate(LocalDateTime.of(2026, 1, 15, 10, 0))
                        .inventoryId(1L)
                        .filmId(10L)
                        .filmTitle("Movie A")
                        .returnDate(null)
                        .build(),
                ActiveRentalDto.builder()
                        .rentalId(102L)
                        .rentalDate(LocalDateTime.of(2026, 1, 16, 11, 0))
                        .inventoryId(2L)
                        .filmId(20L)
                        .filmTitle("Movie B")
                        .returnDate(null)
                        .build()
        );

        when(customerService.getActiveRentalsByCustomerId(customerId)).thenReturn(rentals);

        // Act & Assert
        mockMvc.perform(get("/api/customers/{id}/active-rentals", customerId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].rentalId").value(101))
                .andExpect(jsonPath("$[0].filmTitle").value("Movie A"))
                .andExpect(jsonPath("$[1].rentalId").value(102))
                .andExpect(jsonPath("$[1].filmTitle").value("Movie B"));

        verify(customerService).getActiveRentalsByCustomerId(customerId);
    }

    @Test
    void getActiveRentals_WithNonExistentCustomerId_ReturnsNotFound() throws Exception {
        // Arrange
        Integer customerId = 999;
        when(customerService.getActiveRentalsByCustomerId(customerId))
                .thenThrow(new ResourceNotFoundException("Customer with ID " + customerId + " was not found"));

        // Act & Assert
        mockMvc.perform(get("/api/customers/{id}/active-rentals", customerId))
                .andExpect(status().isNotFound());

        verify(customerService).getActiveRentalsByCustomerId(customerId);
    }
}
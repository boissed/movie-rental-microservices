package com.example.customerservice.client.dto;

import java.util.List;

public record PagedRentalResponse(
        List<RentalItemResponse> data
) {}
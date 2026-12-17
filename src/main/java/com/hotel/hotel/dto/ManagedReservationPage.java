package com.hotel.hotel.dto;

import java.util.List;

public record ManagedReservationPage(List<ManagedReservationRow> items, int page, boolean hasNext) {}

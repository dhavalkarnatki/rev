package com.pms.selfservice.integration.ai.tools;

import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.domain.model.AgentContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Provides known PMS field-to-canonical-field mapping hints.
 * These are static knowledge bases derived from PMS API documentation.
 * Gemini augments these with inferred mappings from the sample file.
 */
@Component
public class MappingHintTool implements AgentTool {

    @Override
    public String getName() {
        return "MappingHintTool";
    }

    @Override
    public Object execute(AgentContext context) {
        PmsType type = context.getPmsType();
        if (type == null) return Map.of("hints", List.of(), "source", "none");
        List<Map<String, Object>> hints = getKnownHints(type);
        return Map.of(
            "pmsType", type.name(),
            "hintCount", hints.size(),
            "hints", hints
        );
    }

    private List<Map<String, Object>> getKnownHints(PmsType type) {
        return switch (type) {
            case OPERA_CLOUD, OPERA_ON_PREM -> List.of(
                hint("reservationId",      "booking.id",              0.99, "Opera: ReservationId"),
                hint("arrivalDate",        "booking.checkInDate",     0.98, "Opera: ArrivalDate (ISO 8601)"),
                hint("departureDate",      "booking.checkOutDate",    0.98, "Opera: DepartureDate (ISO 8601)"),
                hint("roomType",           "room.type",               0.95, "Opera: RoomType code"),
                hint("guestName",          "guest.fullName",          0.90, "Opera: FirstName + LastName concat"),
                hint("confirmationNumber", "booking.confirmationNo",  0.97, "Opera: ConfirmationNumber"),
                hint("rateCode",           "rate.code",               0.93, "Opera: RateCode")
            );
            case MEWS -> List.of(
                hint("Id",                    "booking.id",          0.99, "Mews: Reservation.Id (GUID)"),
                hint("StartUtc",              "booking.checkInDate", 0.98, "Mews: StartUtc UTC timestamp"),
                hint("EndUtc",                "booking.checkOutDate",0.98, "Mews: EndUtc UTC timestamp"),
                hint("CustomerId",            "guest.id",            0.97, "Mews: Customer.Id"),
                hint("TotalAmount.Value",     "folio.totalAmount",   0.95, "Mews: nested TotalAmount object"),
                hint("SpaceTypeId",           "room.typeId",         0.92, "Mews: SpaceType identifier")
            );
            case APALEO -> List.of(
                hint("id",               "booking.id",          0.99, "Apaleo: Reservation id"),
                hint("arrival",          "booking.checkInDate", 0.98, "Apaleo: ISO 8601 date"),
                hint("departure",        "booking.checkOutDate",0.98, "Apaleo: ISO 8601 date"),
                hint("unitGroup.code",   "room.type",           0.95, "Apaleo: UnitGroup code"),
                hint("primaryGuest.email","guest.email",        0.97, "Apaleo: primaryGuest.email")
            );
            case CLOUDBEDS -> List.of(
                hint("reservationID",    "booking.id",          0.99, "Cloudbeds: reservationID"),
                hint("checkIn",          "booking.checkInDate", 0.98, "Cloudbeds: checkIn date string"),
                hint("checkOut",         "booking.checkOutDate",0.98, "Cloudbeds: checkOut date string"),
                hint("guestFirstName",   "guest.firstName",     0.95, "Cloudbeds: split first/last"),
                hint("guestLastName",    "guest.lastName",      0.95, "Cloudbeds: split first/last"),
                hint("roomTypeName",     "room.type",           0.90, "Cloudbeds: roomTypeName string")
            );
            default -> List.of(
                hint("id",            "booking.id",          0.70, "Generic: likely reservation ID"),
                hint("checkin",       "booking.checkInDate", 0.70, "Generic: likely check-in date"),
                hint("checkout",      "booking.checkOutDate",0.70, "Generic: likely check-out date"),
                hint("guest",         "guest.name",          0.65, "Generic: guest name variant")
            );
        };
    }

    private Map<String, Object> hint(String source, String target, double confidence, String notes) {
        return Map.of("sourceField", source, "targetField", target, "confidence", confidence, "notes", notes);
    }
}


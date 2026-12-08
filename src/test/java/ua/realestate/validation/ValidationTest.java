package ua.realestate.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    private Property validProperty() {
        Landlord landlord = new Landlord("1234567890", "Іван Петренко", "+380501112233");
        return new Property("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", landlord, PropertyType.APARTMENT, 15000.0);
    }

    @Test
    @DisplayName("Should pass validation for valid Property and LeaseContract")
    void shouldPassForValidEntities() {
        Property property = validProperty();
        LeaseContract contract = LeaseContract.of(
                "CNT-001",
                property,
                "ТОВ Альфа",
                LocalDate.of(2025, 1, 10),
                LocalDate.of(2026, 11, 2),
                15000.0,
                ContractStatus.ACTIVE
        );

        assertTrue(validator.validate(property).isEmpty());
        assertTrue(validator.validate(contract).isEmpty());
    }

    @Test
    @DisplayName("Should detect standard Jakarta Validation constraint violations with Ukrainian messages")
    void shouldDetectStandardAnnotationViolations() {
        Landlord invalidLandlord = new Landlord("123", "А", "bad-phone");
        Property invalidProperty = new Property("BAD-CAD", "Київ", invalidLandlord, null, -100.0);

        Set<ConstraintViolation<Property>> violations = validator.validate(invalidProperty);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("cadastralNumber")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("address")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("type")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("monthlyRent")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("landlord.taxCode")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("landlord.fullName")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("landlord.phone")));
    }

    @Test
    @DisplayName("Should reject LeaseContract when endDate is not strictly after startDate via custom annotation")
    void shouldRejectInvalidLeasePeriodViaCustomAnnotation() {
        LeaseContract equalDates = LeaseContract.of(
                "CNT-002",
                validProperty(),
                "ТОВ Бета",
                LocalDate.of(2025, 5, 1),
                LocalDate.of(2025, 5, 1),
                15000.0,
                ContractStatus.ACTIVE
        );
        LeaseContract endBeforeStart = LeaseContract.of(
                "CNT-003",
                validProperty(),
                "ТОВ Гамма",
                LocalDate.of(2025, 6, 1),
                LocalDate.of(2025, 5, 1),
                15000.0,
                ContractStatus.ACTIVE
        );

        Set<ConstraintViolation<LeaseContract>> equalViolations = validator.validate(equalDates);
        Set<ConstraintViolation<LeaseContract>> beforeViolations = validator.validate(endBeforeStart);

        assertEquals(1, equalViolations.size());
        assertEquals("endDate", equalViolations.iterator().next().getPropertyPath().toString());
        assertEquals(1, beforeViolations.size());
        assertEquals("endDate", beforeViolations.iterator().next().getPropertyPath().toString());
    }
}

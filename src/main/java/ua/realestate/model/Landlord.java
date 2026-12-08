package ua.realestate.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record Landlord(
        @NotBlank(message = "Податковий код орендодавця не може бути порожнім")
        @Pattern(regexp = "\\d{10}", message = "Податковий код має містити рівно 10 цифр")
        String taxCode,

        @NotBlank(message = "ПІБ орендодавця не може бути порожнім")
        @Size(min = 2, max = 100, message = "ПІБ орендодавця має містити від 2 до 100 символів")
        String fullName,

        @NotBlank(message = "Телефон орендодавця не може бути порожнім")
        @Pattern(regexp = "\\+380\\d{9}", message = "Телефон має відповідати формату +380XXXXXXXXX")
        String phone
) {
    public Landlord {
        taxCode = taxCode == null ? null : taxCode.trim();
        fullName = fullName == null ? null : fullName.trim();
        phone = phone == null ? null : phone.trim();
    }
}

package ua.realestate.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Comparator;
import java.util.Objects;

public class Property implements Comparable<Property> {

    @NotBlank(message = "Кадастровий номер не може бути порожнім")
    @Pattern(regexp = "\\d{10}:\\d{2}:\\d{3}:\\d{4}", message = "Кадастровий номер має відповідати формату XXXXXXXXXX:XX:XXX:XXXX")
    private final String cadastralNumber;

    @NotBlank(message = "Адреса не може бути порожньою")
    @Size(min = 5, max = 200, message = "Адреса має містити від 5 до 200 символів")
    private final String address;

    @NotNull(message = "Орендодавець не може бути null")
    @Valid
    private final Landlord landlord;

    @NotNull(message = "Тип нерухомості не може бути null")
    private final PropertyType type;

    @Positive(message = "Місячна орендна плата має бути додатною")
    private double monthlyRent;

    @JsonCreator
    public Property(
            @JsonProperty("cadastralNumber") String cadastralNumber,
            @JsonProperty("address") String address,
            @JsonProperty("landlord") Landlord landlord,
            @JsonProperty("type") PropertyType type,
            @JsonProperty("monthlyRent") double monthlyRent
    ) {
        this.cadastralNumber = cadastralNumber == null ? null : cadastralNumber.trim();
        this.address = address == null ? null : address.trim();
        this.landlord = landlord;
        this.type = type;
        this.monthlyRent = monthlyRent;
    }

    public final void setMonthlyRent(double monthlyRent) {
        this.monthlyRent = monthlyRent;
    }

    public String getCadastralNumber() {
        return cadastralNumber;
    }

    public String getAddress() {
        return address;
    }

    public Landlord getLandlord() {
        return landlord;
    }

    public PropertyType getType() {
        return type;
    }

    public double getMonthlyRent() {
        return monthlyRent;
    }

    @Override
    public int compareTo(Property other) {
        Objects.requireNonNull(other, "Cannot compare Property to null");
        return Objects.compare(this.cadastralNumber, other.cadastralNumber, Comparator.nullsLast(String::compareTo));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Property property = (Property) o;
        return Objects.equals(cadastralNumber, property.cadastralNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(cadastralNumber);
    }

    @Override
    public String toString() {
        return "Property{" +
                "cadastralNumber='" + cadastralNumber + '\'' +
                ", address='" + address + '\'' +
                ", landlord=" + (landlord != null ? landlord.taxCode() : "null") +
                ", type=" + type +
                ", monthlyRent=" + monthlyRent +
                '}';
    }
}

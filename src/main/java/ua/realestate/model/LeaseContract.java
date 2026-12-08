package ua.realestate.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ua.realestate.validation.ValidLeasePeriod;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;

@ValidLeasePeriod
public class LeaseContract implements Comparable<LeaseContract> {

    @NotBlank(message = "Номер договору не може бути порожнім")
    @Pattern(regexp = "CNT-\\d{3,6}", message = "Номер договору має відповідати формату CNT-XXX")
    private final String contractNumber;

    @NotNull(message = "Об'єкт нерухомості не може бути null")
    @Valid
    private final Property property;

    @NotBlank(message = "Ім'я орендаря не може бути порожнім")
    @Size(min = 2, max = 100, message = "Ім'я орендаря має містити від 2 до 100 символів")
    private final String tenantName;

    @NotNull(message = "Дата початку не може бути null")
    @PastOrPresent(message = "Дата початку не може бути у майбутньому")
    private final LocalDate startDate;

    @NotNull(message = "Дата завершення не може бути null")
    private final LocalDate endDate;

    @Positive(message = "Сума депозиту має бути додатною")
    private final double depositAmount;

    @NotNull(message = "Статус договору не може бути null")
    private ContractStatus status;

    private LeaseContract(String contractNumber, Property property, String tenantName,
                          LocalDate startDate, LocalDate endDate, double depositAmount, ContractStatus status) {
        this.contractNumber = contractNumber == null ? null : contractNumber.trim();
        this.property = property;
        this.tenantName = tenantName == null ? null : tenantName.trim();
        this.startDate = startDate;
        this.endDate = endDate;
        this.depositAmount = depositAmount;
        this.status = status;
    }

    @JsonCreator
    public static LeaseContract of(
            @JsonProperty("contractNumber") String contractNumber,
            @JsonProperty("property") Property property,
            @JsonProperty("tenantName") String tenantName,
            @JsonProperty("startDate") LocalDate startDate,
            @JsonProperty("endDate") LocalDate endDate,
            @JsonProperty("depositAmount") double depositAmount,
            @JsonProperty("status") ContractStatus status
    ) {
        return new LeaseContract(contractNumber, property, tenantName, startDate, endDate, depositAmount, status);
    }

    public final void setStatus(ContractStatus status) {
        this.status = status;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public Property getProperty() {
        return property;
    }

    public String getTenantName() {
        return tenantName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public double getDepositAmount() {
        return depositAmount;
    }

    public ContractStatus getStatus() {
        return status;
    }

    @Override
    public int compareTo(LeaseContract other) {
        Objects.requireNonNull(other, "Cannot compare LeaseContract to null");
        return Objects.compare(this.contractNumber, other.contractNumber, Comparator.nullsLast(String::compareTo));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LeaseContract that = (LeaseContract) o;
        return Objects.equals(contractNumber, that.contractNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(contractNumber);
    }

    @Override
    public String toString() {
        return "LeaseContract{" +
                "contractNumber='" + contractNumber + '\'' +
                ", property=" + (property != null ? property.getCadastralNumber() : "null") +
                ", tenantName='" + tenantName + '\'' +
                ", startDate=" + startDate +
                ", endDate=" + endDate +
                ", depositAmount=" + depositAmount +
                ", status=" + status +
                '}';
    }
}

package ua.realestate.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.realestate.model.LeaseContract;

import java.time.LocalDate;

public class LeasePeriodValidator implements ConstraintValidator<ValidLeasePeriod, LeaseContract> {

    @Override
    public boolean isValid(LeaseContract contract, ConstraintValidatorContext context) {
        if (contract == null) {
            return true;
        }
        LocalDate startDate = contract.getStartDate();
        LocalDate endDate = contract.getEndDate();
        if (startDate == null || endDate == null) {
            return true;
        }
        if (endDate.isAfter(startDate)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("endDate")
                .addConstraintViolation();
        return false;
    }
}

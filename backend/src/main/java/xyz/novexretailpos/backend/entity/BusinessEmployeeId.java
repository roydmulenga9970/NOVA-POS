package xyz.novexretailpos.backend.entity;

import java.io.Serializable;
import java.util.Objects;

public class BusinessEmployeeId implements Serializable {

    private Long business;
    private Long employee;

    public BusinessEmployeeId() {
    }

    public BusinessEmployeeId(Long business, Long employee) {
        this.business = business;
        this.employee = employee;
    }

    public Long getBusiness() { return business; }
    public void setBusiness(Long business) { this.business = business; }

    public Long getEmployee() { return employee; }
    public void setEmployee(Long employee) { this.employee = employee; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BusinessEmployeeId that)) return false;
        return Objects.equals(business, that.business)
                && Objects.equals(employee, that.employee);
    }

    @Override
    public int hashCode() {
        return Objects.hash(business, employee);
    }
}

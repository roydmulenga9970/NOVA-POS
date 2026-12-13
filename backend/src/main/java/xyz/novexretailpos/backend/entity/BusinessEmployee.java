package xyz.novexretailpos.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "business_employees")
@IdClass(BusinessEmployeeId.class)
public class BusinessEmployee {

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "login_name", nullable = false, length = 100)
    private String loginName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmployeeRole role;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BusinessEmployee() {
    }

    public BusinessEmployee(Business business, Employee employee, String loginName, EmployeeRole role) {
        if (business == null || employee == null) {
            throw new IllegalArgumentException("Business and employee are required");
        }
        this.business = business;
        this.employee = employee;
        setLoginName(loginName);
        setRole(role);
        this.active = true;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Business getBusiness() { return business; }
    public Employee getEmployee() { return employee; }

    public String getLoginName() { return loginName; }
    public void setLoginName(String loginName) {
        if (loginName == null || loginName.isBlank() || loginName.trim().length() > 100) {
            throw new IllegalArgumentException("Login name must be 1-100 characters");
        }
        this.loginName = loginName.trim();
    }

    public EmployeeRole getRole() { return role; }
    public void setRole(EmployeeRole role) {
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        this.role = role;
    }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Instant getCreatedAt() { return createdAt; }
}

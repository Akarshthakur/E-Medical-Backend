package com.emedical.admin;

import com.emedical.admin.AdminService.AdminDoctorView;
import com.emedical.admin.AdminService.Dashboard;
import com.emedical.admin.AdminService.StaffRequest;
import com.emedical.admin.AdminService.StaffView;
import com.emedical.auth.AccountService;
import com.emedical.auth.UserIdentity;
import com.emedical.user.DepartmentController.DepartmentDto;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    public record DepartmentRequest(String name) {
    }

    public record EnabledRequest(Boolean enabled) {
    }

    public record ResetRequest(String password) {
    }

    private final AdminService service;
    private final AccountService accounts;

    public AdminController(AdminService service, AccountService accounts) {
        this.service = service;
        this.accounts = accounts;
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard() {
        return service.dashboard();
    }

    @GetMapping("/doctors")
    public List<AdminDoctorView> doctors() {
        return service.doctors();
    }

    @PatchMapping("/doctors/{id}/verify")
    public AdminDoctorView verify(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.verify(user, id);
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentDto addDepartment(@RequestBody DepartmentRequest request) {
        return service.addDepartment(request.name());
    }

    /** For staff and doctors. The id is the user id, not the doctor id. */
    @PatchMapping("/users/{id}/enabled")
    public Map<String, Boolean> setEnabled(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id,
            @RequestBody EnabledRequest request) {
        accounts.setEnabled(user, id, request.enabled());
        return Map.of("enabled", request.enabled());
    }

    @PostMapping("/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id,
            @RequestBody ResetRequest request) {
        accounts.resetPassword(user, id, request.password());
    }

    @GetMapping("/staff")
    public List<StaffView> staff() {
        return service.staff();
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffView addStaff(@AuthenticationPrincipal UserIdentity user, @RequestBody StaffRequest request) {
        return service.addStaff(user, request);
    }
}

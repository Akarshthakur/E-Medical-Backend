package com.emedical.billing;

import com.emedical.auth.UserIdentity;
import com.emedical.billing.BillingService.BillView;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bills")
@PreAuthorize("hasRole('PATIENT')")
public class BillController {

    private final BillingService service;

    public BillController(BillingService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public List<BillView> mine(@AuthenticationPrincipal UserIdentity user) {
        return service.mine(user);
    }

    @PostMapping("/{id}/pay")
    public BillView pay(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.pay(user, id);
    }
}

package com.emedical.billing;

import com.emedical.auth.Role;
import com.emedical.auth.UserIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Payment is off by default: every service is free and patients see no prices. */
@Component
public class PaymentSettings {

    private final boolean enabled;

    public PaymentSettings(@Value("${emedical.payment.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean showsPricesTo(UserIdentity user) {
        return enabled || user.role() != Role.PATIENT;
    }
}
